package mediqueue.queue;

import mediqueue.model.Patient;
import mediqueue.model.PatientStatus;
import mediqueue.model.Urgency;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedList;
import java.util.List;
import java.util.Queue;
import java.util.Set;

/**
 * HospitalQueue — Shared synchronized queue system for patient management.
 *
 * Manages three separate FIFO queues:
 *   1. Emergency Queue (highest priority)
 *   2. Priority Queue
 *   3. Normal / General Queue (lowest priority)
 *
 * Uses the Producer-Consumer pattern:
 *   - Producer: Patient registration (via HospitalService)
 *   - Consumers: Doctor threads (DoctorWorker)
 *
 * Demonstrates:
 *   - Interface implementation (QueueOperations)
 *   - synchronized methods for mutual exclusion
 *   - wait() and notifyAll() inside guarded while loop
 *   - Queue<Patient> with LinkedList, HashSet for duplicate detection, Iterator for safe removal
 */
public class HospitalQueue implements QueueOperations {

    private final Queue<Patient> emergencyQueue;
    private final Queue<Patient> priorityQueue;
    private final Queue<Patient> normalQueue;
    private final Set<Integer> queuedPatientIds;

    private volatile boolean shutdown = false;
    private QueueLogListener logListener;

    public interface QueueLogListener {
        void onQueueEvent(String message);
    }

    public HospitalQueue() {
        this.emergencyQueue = new LinkedList<>();
        this.priorityQueue = new LinkedList<>();
        this.normalQueue = new LinkedList<>();
        this.queuedPatientIds = new HashSet<>();
    }

    public void setLogListener(QueueLogListener listener) {
        this.logListener = listener;
    }

    private void log(String msg) {
        if (logListener != null) {
            logListener.onQueueEvent(msg);
        }
    }

    /**
     * addPatient — Adds a patient to the appropriate queue based on urgency.
     * Producer action. Synchronized with notifyAll().
     */
    @Override
    public synchronized void addPatient(Patient patient) {
        if (patient == null || patient.getUrgency() == null) {
            return;
        }
        int id = patient.getPatientId();
        if (id > 0 && !queuedPatientIds.add(id)) {
            log("[QUEUE] Skipped duplicate enqueue for Patient ID #" + id + ".");
            return;
        }

        enqueueByUrgency(patient);

        log("[QUEUE] Patient '" + patient.getName() + "' (ID: #" + id
                + ") enqueued into " + patient.getUrgency() + " queue.");

        // Notify waiting doctor threads
        notifyAll();
    }

    private void enqueueByUrgency(Patient patient) {
        switch (patient.getUrgency()) {
            case EMERGENCY:
                emergencyQueue.add(patient);
                break;
            case PRIORITY:
                priorityQueue.add(patient);
                break;
            case NORMAL:
                normalQueue.add(patient);
                break;
        }
    }

    /**
     * getNextPatient — Atomically removes and returns the highest-priority waiting patient.
     * Priority rule: EMERGENCY > PRIORITY > NORMAL (FIFO within each category).
     */
    @Override
    public synchronized Patient getNextPatient(String doctorName) {
        while (emergencyQueue.isEmpty() && priorityQueue.isEmpty()
                && normalQueue.isEmpty() && !shutdown) {
            try {
                log("[DOCTOR] " + doctorName + " waiting for patients (queue empty).");
                wait();
            } catch (InterruptedException e) {
                if (shutdown) {
                    return null;
                }
                Thread.currentThread().interrupt();
                return null;
            }
        }

        if (shutdown) {
            return null;
        }

        // Atomic dequeue
        Patient nextPatient;
        if (!emergencyQueue.isEmpty()) {
            nextPatient = emergencyQueue.poll();
        } else if (!priorityQueue.isEmpty()) {
            nextPatient = priorityQueue.poll();
        } else {
            nextPatient = normalQueue.poll();
        }

        if (nextPatient != null) {
            if (nextPatient.getPatientId() > 0) {
                queuedPatientIds.remove(nextPatient.getPatientId());
            }
            // Transition status atomically under queue lock to prevent edit/delete race
            nextPatient.setStatus(PatientStatus.IN_TREATMENT);
            nextPatient.setAssignedDoctor(doctorName);
            log("[QUEUE] Patient '" + nextPatient.getName() + "' (ID: #" + nextPatient.getPatientId()
                    + ", " + nextPatient.getUrgency() + ") assigned to " + doctorName + ".");
        }

        return nextPatient;
    }

    /**
     * Safely removes a waiting patient from whichever queue holds them using Iterator.remove().
     */
    @Override
    public synchronized boolean removePatientById(int patientId) {
        boolean removed = removeFromQueue(emergencyQueue, patientId)
                || removeFromQueue(priorityQueue, patientId)
                || removeFromQueue(normalQueue, patientId);

        if (removed) {
            queuedPatientIds.remove(patientId);
            log("[QUEUE] Patient ID #" + patientId + " removed from waiting queue.");
        }
        return removed;
    }

    /**
     * Updates a waiting patient's details in the queue.
     * If urgency changed, moves the patient to the new urgency queue while keeping FIFO in the target queue.
     * Returns true if the patient is still WAITING (or updated in place), false if already dequeued.
     */
    public synchronized boolean updateWaitingPatient(int patientId, String newName, int newAge,
                                                     String newSymptoms, Urgency newUrgency) {
        Patient target = findInQueues(patientId);
        if (target == null || target.getStatus() != PatientStatus.WAITING) {
            return false;
        }

        Urgency oldUrgency = target.getUrgency();
        target.setName(newName);
        target.setAge(newAge);
        target.setSymptoms(newSymptoms);

        if (oldUrgency != newUrgency) {
            removeFromQueue(emergencyQueue, patientId);
            removeFromQueue(priorityQueue, patientId);
            removeFromQueue(normalQueue, patientId);
            target.setUrgency(newUrgency);
            enqueueByUrgency(target);
            log("[QUEUE] Patient ID #" + patientId + " moved from " + oldUrgency + " to " + newUrgency + " queue.");
        }
        return true;
    }

    private Patient findInQueues(int patientId) {
        for (Patient p : emergencyQueue) {
            if (p.getPatientId() == patientId) return p;
        }
        for (Patient p : priorityQueue) {
            if (p.getPatientId() == patientId) return p;
        }
        for (Patient p : normalQueue) {
            if (p.getPatientId() == patientId) return p;
        }
        return null;
    }

    private boolean removeFromQueue(Queue<Patient> queue, int patientId) {
        Iterator<Patient> iterator = queue.iterator();
        while (iterator.hasNext()) {
            Patient p = iterator.next();
            if (p.getPatientId() == patientId) {
                iterator.remove();
                return true;
            }
        }
        return false;
    }

    @Override
    public synchronized boolean containsPatient(int patientId) {
        return queuedPatientIds.contains(patientId);
    }

    @Override
    public synchronized void shutdown() {
        this.shutdown = true;
        notifyAll();
    }

    @Override
    public boolean isShutdown() {
        return shutdown;
    }

    public synchronized int getEmergencyCount() {
        return emergencyQueue.size();
    }

    public synchronized int getPriorityCount() {
        return priorityQueue.size();
    }

    public synchronized int getNormalCount() {
        return normalQueue.size();
    }

    @Override
    public synchronized int getTotalWaiting() {
        return emergencyQueue.size() + priorityQueue.size() + normalQueue.size();
    }

    @Override
    public synchronized List<Patient> getAllWaitingPatients() {
        List<Patient> list = new ArrayList<>();
        list.addAll(emergencyQueue);
        list.addAll(priorityQueue);
        list.addAll(normalQueue);
        return list;
    }

    public synchronized List<Patient> getEmergencyQueueList() {
        return new ArrayList<>(emergencyQueue);
    }

    public synchronized List<Patient> getPriorityQueueList() {
        return new ArrayList<>(priorityQueue);
    }

    public synchronized List<Patient> getNormalQueueList() {
        return new ArrayList<>(normalQueue);
    }
}
