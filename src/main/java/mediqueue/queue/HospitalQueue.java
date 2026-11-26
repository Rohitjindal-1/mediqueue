package mediqueue.queue;

import mediqueue.model.Patient;
import mediqueue.model.Urgency;

import java.util.LinkedList;
import java.util.Queue;

/**
 * HospitalQueue — Shared synchronized queue system for patient management.
 * 
 * This is the CORE multithreading class of the project.
 * 
 * It manages three separate FIFO queues:
 *   1. Emergency Queue (highest priority)
 *   2. Priority Queue
 *   3. Normal Queue (lowest priority)
 * 
 * Uses the Producer-Consumer pattern:
 *   - Producer: Patient registration (GUI thread via HospitalService)
 *   - Consumers: Doctor threads (DoctorWorker)
 * 
 * Demonstrates:
 *   - synchronized methods (mutual exclusion / critical sections)
 *   - wait() and notifyAll() (inter-thread communication)
 *   - Queue<Patient> with LinkedList (Collections Framework + Generics)
 *   - Race condition prevention (atomic dequeue operation)
 *   - while loop around wait() (spurious wakeup protection)
 * 
 * IMPORTANT: The queue lock is held ONLY during enqueue/dequeue.
 * Treatment simulation and database operations happen OUTSIDE the lock
 * so all three doctors can treat patients concurrently.
 */
public class HospitalQueue {

    // Three separate FIFO queues — using Queue<Patient> with LinkedList
    private final Queue<Patient> emergencyQueue;
    private final Queue<Patient> priorityQueue;
    private final Queue<Patient> normalQueue;

    // Flag to signal doctor threads to shut down gracefully
    private volatile boolean shutdown = false;

    /**
     * Constructor — initializes three empty queues.
     */
    public HospitalQueue() {
        this.emergencyQueue = new LinkedList<>();
        this.priorityQueue = new LinkedList<>();
        this.normalQueue = new LinkedList<>();
    }

    /**
     * addPatient — Adds a patient to the appropriate queue based on urgency.
     * 
     * This is the PRODUCER operation.
     * 
     * synchronized: Only one thread can add a patient at a time.
     * notifyAll(): Wakes up all waiting doctor threads so one can pick up the patient.
     * 
     * @param patient the patient to enqueue
     */
    public synchronized void addPatient(Patient patient) {
        // Add to the correct queue based on urgency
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

        // Timestamp for console logging
        String timestamp = java.time.LocalTime.now().toString().substring(0, 8);
        System.out.println("[" + timestamp + "] [QUEUE] Patient '" + patient.getName()
                + "' (ID: " + patient.getPatientId()
                + ") added to " + patient.getUrgency() + " queue");

        // Wake up ALL waiting doctor threads — one of them will pick up this patient.
        // We use notifyAll() instead of notify() because multiple doctors might be waiting,
        // and we want to ensure at least one gets the signal.
        notifyAll();
    }

    /**
     * getNextPatient — Removes and returns the highest-priority waiting patient.
     * 
     * This is the CONSUMER operation.
     * 
     * Priority rule: EMERGENCY > PRIORITY > NORMAL
     * Within the same urgency, patients are served in FIFO order (guaranteed by LinkedList).
     * 
     * synchronized: Only one thread can remove a patient at a time.
     *               This prevents the SAME patient from being assigned to TWO doctors.
     * 
     * wait(): If all queues are empty, the doctor thread sleeps here until
     *         a new patient is registered (addPatient calls notifyAll).
     * 
     * The while loop around wait() protects against spurious wakeups —
     * the thread rechecks the queue condition after waking up.
     * 
     * @param doctorName name of the doctor requesting a patient (for logging)
     * @return the next patient, or null if shutdown was signaled
     */
    public synchronized Patient getNextPatient(String doctorName) {
        // Wait while all queues are empty AND we're not shutting down
        while (emergencyQueue.isEmpty() && priorityQueue.isEmpty()
                && normalQueue.isEmpty() && !shutdown) {
            try {
                String timestamp = java.time.LocalTime.now().toString().substring(0, 8);
                System.out.println("[" + timestamp + "] [DOCTOR] " + doctorName
                        + " — waiting for patients...");
                wait();     // Release lock and sleep until notifyAll() is called
            } catch (InterruptedException e) {
                // Thread was interrupted — check if we should shut down
                if (shutdown) {
                    return null;
                }
                Thread.currentThread().interrupt();
                return null;
            }
        }

        // If shutdown was signaled, return null to stop the doctor thread
        if (shutdown) {
            return null;
        }

        // ===== ATOMIC DEQUEUE OPERATION =====
        // This entire block runs inside the synchronized method,
        // so no two doctors can grab the same patient.
        Patient nextPatient;

        if (!emergencyQueue.isEmpty()) {
            nextPatient = emergencyQueue.poll();     // Remove from head (FIFO)
        } else if (!priorityQueue.isEmpty()) {
            nextPatient = priorityQueue.poll();
        } else {
            nextPatient = normalQueue.poll();
        }

        if (nextPatient != null) {
            String timestamp = java.time.LocalTime.now().toString().substring(0, 8);
            System.out.println("[" + timestamp + "] [QUEUE] Patient '" + nextPatient.getName()
                    + "' (ID: " + nextPatient.getPatientId()
                    + ", " + nextPatient.getUrgency()
                    + ") assigned to " + doctorName);
        }

        return nextPatient;
    }

    /**
     * Signals all doctor threads to stop waiting and shut down.
     * Called during application exit.
     */
    public synchronized void shutdown() {
        this.shutdown = true;
        notifyAll();    // Wake up all waiting doctors so they can exit
    }

    /**
     * Returns true if the shutdown signal has been sent.
     */
    public boolean isShutdown() {
        return shutdown;
    }

    // ===== Queue size getters (for dashboard display) =====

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
}
