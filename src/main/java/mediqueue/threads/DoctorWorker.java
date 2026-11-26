package mediqueue.threads;

import mediqueue.model.Doctor;
import mediqueue.model.Patient;
import mediqueue.model.PatientStatus;
import mediqueue.queue.HospitalQueue;

import java.time.LocalDateTime;

/**
 * DoctorWorker — Runnable that simulates a doctor treating patients.
 * 
 * Each DoctorWorker runs in its own Thread. Three instances are created
 * at application startup — one for each doctor.
 * 
 * Demonstrates:
 *   - Runnable interface
 *   - Thread lifecycle (running -> waiting -> running -> terminated)
 *   - Producer-Consumer model (Doctor is Consumer)
 *   - Inter-thread communication with wait() and notifyAll() for manual completion
 *   - Zero busy-waiting (thread is suspended on monitor lock until operator signals)
 *   - Thread-safe coordination without holding the shared queue lock
 */
public class DoctorWorker implements Runnable {

    private final Doctor doctor;
    private final HospitalQueue hospitalQueue;
    private final DoctorUpdateListener listener;

    // Lock object for manual completion coordination
    private final Object manualCompletionLock = new Object();
    private boolean manualReleaseSignal = false;

    /**
     * Callback interface for notifying the service layer about treatment events.
     */
    public interface DoctorUpdateListener {
        void onTreatmentStarted(Doctor doctor, Patient patient);
        void onTreatmentCompleted(Doctor doctor, Patient patient);
        void onDoctorAvailable(Doctor doctor);
    }

    public DoctorWorker(Doctor doctor, HospitalQueue hospitalQueue, DoctorUpdateListener listener) {
        this.doctor = doctor;
        this.hospitalQueue = hospitalQueue;
        this.listener = listener;
    }

    @Override
    public void run() {
        // Main consumer loop
        while (!hospitalQueue.isShutdown() && !Thread.currentThread().isInterrupted()) {

            // Step 1: Request next patient (blocks inside getNextPatient if queues are empty)
            Patient patient = hospitalQueue.getNextPatient(doctor.getName());

            if (patient == null) {
                break; // Shutdown signaled or interrupted
            }

            // Step 2: Assign patient & transition status to IN_TREATMENT
            doctor.setAvailable(false);
            doctor.setCurrentPatient(patient);
            patient.setStatus(PatientStatus.IN_TREATMENT);
            patient.setAssignedDoctor(doctor.getName());
            patient.setTreatmentStartedAt(LocalDateTime.now());

            if (listener != null) {
                listener.onTreatmentStarted(doctor, patient);
            }

            // Step 3: Keep patient under treatment until operator manually completes it
            // Block cleanly using wait() on manualCompletionLock — zero busy-waiting
            synchronized (manualCompletionLock) {
                manualReleaseSignal = false;
                while (!manualReleaseSignal && !hospitalQueue.isShutdown()
                        && !Thread.currentThread().isInterrupted()) {
                    try {
                        manualCompletionLock.wait();
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                        break;
                    }
                }
            }

            // Step 4: Complete treatment & transition status to COMPLETED
            patient.setStatus(PatientStatus.COMPLETED);
            patient.setTreatmentCompletedAt(LocalDateTime.now());
            doctor.setCurrentPatient(null);
            doctor.setAvailable(true);

            if (listener != null) {
                listener.onTreatmentCompleted(doctor, patient);
                listener.onDoctorAvailable(doctor);
            }
        }
    }

    /**
     * Signals this doctor thread to complete treatment and become available.
     * Called by HospitalService when the operator triggers manual completion for this doctor.
     */
    public void signalManualCompletion() {
        synchronized (manualCompletionLock) {
            manualReleaseSignal = true;
            manualCompletionLock.notifyAll();
        }
    }

    public Doctor getDoctor() {
        return doctor;
    }
}
