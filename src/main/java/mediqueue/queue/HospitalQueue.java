package mediqueue.queue;

import mediqueue.model.Patient;

import java.util.LinkedList;
import java.util.Queue;

/**
 * HospitalQueue — Shared synchronized queue system for patient management.
 * 
 * Manages three separate FIFO queues:
 *   1. Emergency Queue (highest priority)
 *   2. Priority Queue
 *   3. Normal Queue (lowest priority)
 * 
 * Uses the Producer-Consumer pattern:
 *   - Producer: Patient registration (via HospitalService)
 *   - Consumers: Doctor threads (DoctorWorker)
 * 
 * Demonstrates:
 *   - synchronized methods for mutual exclusion
 *   - wait() and notifyAll() for inter-thread signaling
 *   - Queue<Patient> with LinkedList (Collections Framework + Generics)
 *   - Atomic dequeue operation preventing duplicate patient assignments
 *   - while loop around wait() against spurious wakeups
 */
public class HospitalQueue {

    private final Queue<Patient> emergencyQueue;
    private final Queue<Patient> priorityQueue;
    private final Queue<Patient> normalQueue;

    private volatile boolean shutdown = false;
    private QueueLogListener logListener;

    public interface QueueLogListener {
        void onQueueEvent(String message);
    }

    public HospitalQueue() {
        this.emergencyQueue = new LinkedList<>();
        this.priorityQueue = new LinkedList<>();
        this.normalQueue = new LinkedList<>();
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
    public synchronized void addPatient(Patient patient) {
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

        log("[QUEUE] Patient '" + patient.getName() + "' (ID: #" + patient.getPatientId()
                + ") enqueued into " + patient.getUrgency() + " queue.");

        // Notify waiting doctor threads
        notifyAll();
    }

    /**
     * getNextPatient — Removes and returns the highest-priority waiting patient.
     * Consumer action.
     * Priority rule: EMERGENCY > PRIORITY > NORMAL (FIFO within urgency).
     */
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
            log("[QUEUE] Patient '" + nextPatient.getName() + "' (ID: #" + nextPatient.getPatientId()
                    + ", " + nextPatient.getUrgency() + ") assigned to " + doctorName + ".");
        }

        return nextPatient;
    }

    public synchronized void shutdown() {
        this.shutdown = true;
        notifyAll();
    }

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

    public synchronized int getTotalWaiting() {
        return emergencyQueue.size() + priorityQueue.size() + normalQueue.size();
    }

    /**
     * Returns an ordered snapshot of all patients currently waiting in the queues.
     * Order strictly matches priority: Emergency first, then Priority, then Normal.
     */
    public synchronized java.util.List<Patient> getAllWaitingPatients() {
        java.util.List<Patient> list = new java.util.ArrayList<>();
        list.addAll(emergencyQueue);
        list.addAll(priorityQueue);
        list.addAll(normalQueue);
        return list;
    }

    public synchronized java.util.List<Patient> getEmergencyQueueList() {
        return new java.util.ArrayList<>(emergencyQueue);
    }

    public synchronized java.util.List<Patient> getPriorityQueueList() {
        return new java.util.ArrayList<>(priorityQueue);
    }

    public synchronized java.util.List<Patient> getNormalQueueList() {
        return new java.util.ArrayList<>(normalQueue);
    }
}
