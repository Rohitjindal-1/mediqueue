package mediqueue.threads;

import mediqueue.model.Doctor;
import mediqueue.model.Patient;
import mediqueue.model.PatientStatus;
import mediqueue.queue.HospitalQueue;

import java.time.LocalDateTime;
import java.time.LocalTime;

/**
 * DoctorWorker — Runnable that simulates a doctor treating patients.
 * 
 * Each DoctorWorker runs in its own Thread. Three instances are created
 * at application startup — one for each doctor.
 * 
 * This class implements the CONSUMER side of the Producer-Consumer pattern:
 *   - It continuously requests the next patient from HospitalQueue.
 *   - If no patients are waiting, it blocks (waits) inside getNextPatient().
 *   - When a patient is available, it simulates treatment using Thread.sleep().
 *   - After treatment, it updates the patient status and loops back.
 * 
 * Demonstrates:
 *   - Runnable interface
 *   - Thread lifecycle (running → waiting → running → terminated)
 *   - Thread.sleep() for simulating work
 *   - InterruptedException handling
 *   - Concurrent execution (3 doctors treat different patients simultaneously)
 * 
 * IMPORTANT DESIGN DECISIONS:
 *   - The queue lock is NOT held during Thread.sleep() or DB operations.
 *     This allows other doctors to dequeue patients concurrently.
 *   - Database updates are performed via callback (listener pattern)
 *     so this class doesn't depend on the database layer directly.
 */
public class DoctorWorker implements Runnable {

    // ===== Treatment duration (configurable constant) =====
    // Set to 10 seconds for classroom demo. Change to test faster.
    public static final int TREATMENT_DURATION_MS = 10_000;  // 10 seconds

    private final Doctor doctor;
    private final HospitalQueue hospitalQueue;
    private final DoctorUpdateListener listener;    // Callback for status updates

    /**
     * Callback interface for notifying the service layer about treatment events.
     * This avoids coupling DoctorWorker directly to the database or GUI.
     */
    public interface DoctorUpdateListener {
        /** Called when a doctor starts treating a patient. */
        void onTreatmentStarted(Doctor doctor, Patient patient);

        /** Called when a doctor finishes treating a patient. */
        void onTreatmentCompleted(Doctor doctor, Patient patient);

        /** Called when a doctor becomes available (waiting for next patient). */
        void onDoctorAvailable(Doctor doctor);
    }

    /**
     * Constructor.
     * 
     * @param doctor        the Doctor model object
     * @param hospitalQueue the shared queue system
     * @param listener      callback for treatment events
     */
    public DoctorWorker(Doctor doctor, HospitalQueue hospitalQueue, DoctorUpdateListener listener) {
        this.doctor = doctor;
        this.hospitalQueue = hospitalQueue;
        this.listener = listener;
    }

    /**
     * run() — The main loop that runs in the doctor's thread.
     * 
     * Loop: 
     *   1. Wait for / get next patient from queue (synchronized — holds lock briefly)
     *   2. Start treatment (update status, notify listener)
     *   3. Simulate treatment with Thread.sleep() (NO lock held — other doctors work freely)
     *   4. Complete treatment (update status, notify listener)
     *   5. Repeat
     * 
     * The loop exits when:
     *   - hospitalQueue.shutdown() is called (returns null patient)
     *   - The thread is interrupted
     */
    @Override
    public void run() {
        String timestamp = LocalTime.now().toString().substring(0, 8);
        System.out.println("[" + timestamp + "] [DOCTOR] " + doctor.getName() + " — thread started");

        // Main doctor loop — keeps running until shutdown
        while (!hospitalQueue.isShutdown() && !Thread.currentThread().isInterrupted()) {

            // ===== STEP 1: Get next patient (synchronized inside getNextPatient) =====
            // This call BLOCKS if all queues are empty (wait() inside).
            // The lock is released during wait() and re-acquired when woken up.
            Patient patient = hospitalQueue.getNextPatient(doctor.getName());

            // If null, shutdown was signaled or thread was interrupted
            if (patient == null) {
                break;
            }

            // ===== STEP 2: Start treatment =====
            // These updates happen OUTSIDE the queue lock
            doctor.setAvailable(false);
            doctor.setCurrentPatient(patient);
            patient.setStatus(PatientStatus.IN_TREATMENT);
            patient.setAssignedDoctor(doctor.getName());
            patient.setTreatmentStartedAt(LocalDateTime.now());

            timestamp = LocalTime.now().toString().substring(0, 8);
            System.out.println("[" + timestamp + "] [DOCTOR] " + doctor.getName()
                    + " — started treating Patient '" + patient.getName()
                    + "' (ID: " + patient.getPatientId()
                    + ", " + patient.getUrgency() + ")");

            // Notify the service layer (updates DB and GUI)
            if (listener != null) {
                listener.onTreatmentStarted(doctor, patient);
            }

            // ===== STEP 3: Simulate treatment with Thread.sleep() =====
            // NO LOCK IS HELD HERE — other doctors can dequeue and treat concurrently!
            try {
                Thread.sleep(TREATMENT_DURATION_MS);
            } catch (InterruptedException e) {
                // If interrupted during sleep, complete the current treatment
                // before shutting down (don't abandon a patient mid-treatment)
                Thread.currentThread().interrupt();
            }

            // ===== STEP 4: Complete treatment =====
            patient.setStatus(PatientStatus.COMPLETED);
            patient.setTreatmentCompletedAt(LocalDateTime.now());
            doctor.setCurrentPatient(null);
            doctor.setAvailable(true);

            timestamp = LocalTime.now().toString().substring(0, 8);
            System.out.println("[" + timestamp + "] [DOCTOR] " + doctor.getName()
                    + " — completed treating Patient '" + patient.getName()
                    + "' (ID: " + patient.getPatientId() + ")");

            // Notify the service layer (updates DB and GUI)
            if (listener != null) {
                listener.onTreatmentCompleted(doctor, patient);
                listener.onDoctorAvailable(doctor);
            }
        }

        timestamp = LocalTime.now().toString().substring(0, 8);
        System.out.println("[" + timestamp + "] [DOCTOR] " + doctor.getName() + " — thread stopped");
    }

    // ===== Getter =====

    public Doctor getDoctor() {
        return doctor;
    }
}
