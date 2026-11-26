package mediqueue.service;

import mediqueue.database.DatabaseConnection;
import mediqueue.database.PatientDAO;
import mediqueue.exception.InvalidPatientException;
import mediqueue.model.Doctor;
import mediqueue.model.Patient;
import mediqueue.model.PatientStatus;
import mediqueue.model.Urgency;
import mediqueue.queue.HospitalQueue;
import mediqueue.threads.DoctorWorker;

import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * HospitalService — Central controller connecting Queue, Database, Multithreading and UI.
 *
 * Supports Dual Mode:
 *   - Online Mode: Real MySQL persistence via JDBC PatientDAO.
 *   - Offline / Standalone Mode: In-memory persistence so student can always
 *     demonstrate multithreading without being blocked by MySQL setup.
 */
public class HospitalService implements DoctorWorker.DoctorUpdateListener {

    private final HospitalQueue queue;
    private final PatientDAO patientDAO;
    private final List<Doctor> doctors;
    private final List<Thread> doctorThreads;
    private final List<ServiceUpdateListener> updateListeners;
    private final List<Patient> inMemoryPatients;
    private final AtomicInteger inMemoryIdCounter;

    public interface ServiceUpdateListener {
        void onDataChanged();
        void onDoctorUpdated(Doctor doctor);
        void onLogMessage(String message);
    }

    public HospitalService() {
        this.queue = new HospitalQueue();
        this.patientDAO = new PatientDAO();
        this.doctors = new ArrayList<>();
        this.doctorThreads = new ArrayList<>();
        this.updateListeners = new ArrayList<>();
        this.inMemoryPatients = Collections.synchronizedList(new ArrayList<>());
        this.inMemoryIdCounter = new AtomicInteger(100);

        initializeDoctors();
    }

    public void addUpdateListener(ServiceUpdateListener listener) {
        if (listener != null) {
            updateListeners.add(listener);
        }
    }

    private void notifyDataChanged() {
        for (ServiceUpdateListener listener : updateListeners) {
            listener.onDataChanged();
        }
    }

    private void notifyDoctorUpdated(Doctor doctor) {
        for (ServiceUpdateListener listener : updateListeners) {
            listener.onDoctorUpdated(doctor);
        }
    }

    private void log(String message) {
        String timestamp = java.time.LocalTime.now().toString().substring(0, 8);
        String formatted = "[" + timestamp + "] " + message;
        System.out.println(formatted);
        for (ServiceUpdateListener listener : updateListeners) {
            listener.onLogMessage(formatted);
        }
    }

    private void initializeDoctors() {
        doctors.add(new Doctor("Dr. Sharma (Doctor 1)", 45));
        doctors.add(new Doctor("Dr. Verma (Doctor 2)", 38));
        doctors.add(new Doctor("Dr. Patel (Doctor 3)", 50));
    }

    public void start() {
        if (DatabaseConnection.isConfigured()) {
            recoverPreviousSession();
        }

        for (Doctor doctor : doctors) {
            DoctorWorker worker = new DoctorWorker(doctor, queue, this);
            Thread t = new Thread(worker, doctor.getName() + "-Thread");
            doctorThreads.add(t);
            t.start();
        }

        log("[SYSTEM] Hospital service active. 3 doctor threads running.");
    }

    private void recoverPreviousSession() {
        try {
            int resetCount = patientDAO.resetInTreatmentPatients();
            if (resetCount > 0) {
                log("[RECOVERY] Reset " + resetCount + " unfinished patient(s) to WAITING status.");
            }

            List<Patient> waitingPatients = patientDAO.getPatientsByStatus(PatientStatus.WAITING);
            waitingPatients.sort(Comparator.comparing(Patient::getRegisteredAt));

            for (Patient p : waitingPatients) {
                queue.addPatient(p);
            }
            log("[RECOVERY] Enqueued " + waitingPatients.size() + " waiting patient(s) from database.");
        } catch (SQLException e) {
            log("[RECOVERY] Could not load database records: " + e.getMessage());
        }
    }

    /**
     * Registers a new patient.
     * If MySQL is configured, persists to MySQL.
     * If MySQL is not configured or offline, assigns an in-memory ID and operates in in-memory mode.
     */
    public Patient registerPatient(String name, String ageText, String symptoms, Urgency urgency)
            throws InvalidPatientException, SQLException {

        if (name == null || name.trim().isEmpty()) {
            throw new InvalidPatientException("Patient name cannot be empty.");
        }
        if (symptoms == null || symptoms.trim().isEmpty()) {
            throw new InvalidPatientException("Symptoms description cannot be empty.");
        }
        if (urgency == null) {
            throw new InvalidPatientException("Please select an urgency category.");
        }

        int age;
        try {
            age = Integer.parseInt(ageText.trim());
            if (age <= 0 || age > 150) {
                throw new InvalidPatientException("Age must be between 1 and 150.");
            }
        } catch (NumberFormatException e) {
            throw new InvalidPatientException("Age must be a valid integer number.");
        }

        Patient patient = new Patient(name.trim(), age, symptoms.trim(), urgency);

        // --- Database Persistence or In-Memory Assignment ---
        if (DatabaseConnection.isConfigured()) {
            try {
                boolean inserted = patientDAO.insertPatient(patient);
                if (!inserted) {
                    throw new SQLException("Failed to generate database record for patient.");
                }
            } catch (SQLException e) {
                // If database fails unexpectedly, fall back to in-memory ID
                patient.setPatientId(inMemoryIdCounter.incrementAndGet());
                inMemoryPatients.add(patient);
                log("[DATABASE WARNING] Could not save to MySQL (" + e.getMessage() + "). Operating in in-memory mode.");
            }
        } else {
            // Standalone / Offline mode: Generate unique in-memory ID
            patient.setPatientId(inMemoryIdCounter.incrementAndGet());
            inMemoryPatients.add(patient);
        }

        log("[REGISTRATION] Patient registered: " + patient.getName() + " [ID: #" + patient.getPatientId() + ", Urgency: " + urgency + "]");

        // Add to Queue (Producer Operation)
        queue.addPatient(patient);

        notifyDataChanged();
        return patient;
    }

    @Override
    public void onTreatmentStarted(Doctor doctor, Patient patient) {
        if (DatabaseConnection.isConfigured()) {
            try {
                patientDAO.updateTreatmentStarted(patient.getPatientId(), doctor.getName(), patient.getTreatmentStartedAt());
            } catch (SQLException ignored) {}
        }
        log("[DOCTOR] " + doctor.getName() + " started treating " + patient.getName() + " (ID: #" + patient.getPatientId() + ")");
        notifyDoctorUpdated(doctor);
        notifyDataChanged();
    }

    @Override
    public void onTreatmentCompleted(Doctor doctor, Patient patient) {
        if (DatabaseConnection.isConfigured()) {
            try {
                patientDAO.updateTreatmentCompleted(patient.getPatientId(), patient.getTreatmentCompletedAt());
            } catch (SQLException ignored) {}
        }
        log("[DOCTOR] " + doctor.getName() + " finished treatment for " + patient.getName() + " (ID: #" + patient.getPatientId() + ")");
        notifyDoctorUpdated(doctor);
        notifyDataChanged();
    }

    @Override
    public void onDoctorAvailable(Doctor doctor) {
        notifyDoctorUpdated(doctor);
    }

    public List<Patient> getAllPatients() {
        if (DatabaseConnection.isConfigured()) {
            try {
                List<Patient> dbList = patientDAO.getAllPatients();
                if (!dbList.isEmpty()) {
                    return dbList;
                }
            } catch (SQLException ignored) {}
        }
        // Fallback to in-memory list (sorted newest first)
        List<Patient> copy = new ArrayList<>(inMemoryPatients);
        copy.sort((p1, p2) -> p2.getRegisteredAt().compareTo(p1.getRegisteredAt()));
        return copy;
    }

    public List<Patient> searchPatients(String query) {
        if (query == null || query.trim().isEmpty()) {
            return getAllPatients();
        }
        String q = query.trim().toLowerCase();
        List<Patient> all = getAllPatients();
        List<Patient> filtered = new ArrayList<>();
        for (Patient p : all) {
            if (p.getName().toLowerCase().contains(q) || String.valueOf(p.getPatientId()).contains(q)) {
                filtered.add(p);
            }
        }
        return filtered;
    }

    public int getEmergencyWaitingCount() {
        return queue.getEmergencyCount();
    }

    public int getPriorityWaitingCount() {
        return queue.getPriorityCount();
    }

    public int getNormalWaitingCount() {
        return queue.getNormalCount();
    }

    public int getCompletedCount() {
        if (DatabaseConnection.isConfigured()) {
            try {
                return patientDAO.getCompletedCount();
            } catch (SQLException ignored) {}
        }
        int count = 0;
        synchronized (inMemoryPatients) {
            for (Patient p : inMemoryPatients) {
                if (p.getStatus() == PatientStatus.COMPLETED) {
                    count++;
                }
            }
        }
        return count;
    }

    public List<Doctor> getDoctors() {
        return doctors;
    }

    public HospitalQueue getQueue() {
        return queue;
    }

    public void shutdown() {
        log("[SHUTDOWN] Shutting down hospital service...");
        queue.shutdown();

        for (Thread t : doctorThreads) {
            t.interrupt();
        }

        for (Thread t : doctorThreads) {
            try {
                t.join(1000);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
        log("[SHUTDOWN] All doctor threads stopped safely.");
    }
}
