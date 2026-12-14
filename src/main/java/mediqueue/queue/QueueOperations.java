package mediqueue.queue;

import mediqueue.model.Patient;

import java.util.List;

/**
 * QueueOperations — Interface defining the contract for patient triage queues.
 *
 * Demonstrates:
 *   - Interface-based abstraction for queue scheduling
 *   - Decoupling service/worker callers from concrete queue implementation
 */
public interface QueueOperations {

    void addPatient(Patient patient);

    Patient getNextPatient(String doctorName);

    boolean removePatientById(int patientId);

    boolean containsPatient(int patientId);

    List<Patient> getAllWaitingPatients();

    int getTotalWaiting();

    void shutdown();

    boolean isShutdown();
}
