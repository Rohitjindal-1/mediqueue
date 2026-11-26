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
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * HospitalService — Central controller connecting Queue, Database, Multithreading and UI.
 *
 * Demonstrates:
 *   - Service layer architecture
 *   - Thread lifecycle & coordination
 *   - Clean decoupled activity logging buffer
 *   - Manual treatment completion workflow (operator-driven with zero busy-waiting)
 *   - Dual database / in-memory fallback
 */
public class HospitalService implements DoctorWorker.DoctorUpdateListener {

    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm:ss");

    private final HospitalQueue queue;
    private final PatientDAO patientDAO;
    private final List<Doctor> doctors;
    private final List<DoctorWorker> doctorWorkers;
    private final List<Thread> doctorThreads;
    private final List<ServiceUpdateListener> updateListeners;
    private final List<Patient> inMemoryPatients;
    private final AtomicInteger inMemoryIdCounter;
    private final List<String> activityLogs;

    // Mutex lock to ensure manual completion is strictly atomic and cannot complete twice
    private final Object completionLock = new Object();

    public interface ServiceUpdateListener {
        void onDataChanged();
        void onDoctorUpdated(Doctor doctor);
        void onLogMessage(String message);
    }

    public HospitalService() {
        this.queue = new HospitalQueue();
        this.patientDAO = new PatientDAO();
        this.doctors = new ArrayList<>();
        this.doctorWorkers = new ArrayList<>();
        this.doctorThreads = new ArrayList<>();
        this.updateListeners = new ArrayList<>();
        this.inMemoryPatients = Collections.synchronizedList(new ArrayList<>());
        this.inMemoryIdCounter = new AtomicInteger(100);
        this.activityLogs = Collections.synchronizedList(new ArrayList<>());

        // Route queue events to the centralized log buffer
        this.queue.setLogListener(this::log);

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

    /**
     * Centralized thread-safe activity logging.
     * Stores log entries in an in-memory buffer without polluting System.out asynchronously.
     */
    public void log(String message) {
        String timestamp = LocalTime.now().format(TIME_FORMAT);
        String formatted = "[" + timestamp + "] " + message;
        activityLogs.add(formatted);

        // Cap buffer to last 200 messages to manage memory
        if (activityLogs.size() > 200) {
            activityLogs.remove(0);
        }

        for (ServiceUpdateListener listener : updateListeners) {
            listener.onLogMessage(formatted);
        }
    }

    public List<String> getRecentActivityLogs(int count) {
        synchronized (activityLogs) {
            int size = activityLogs.size();
            int start = Math.max(0, size - count);
            return new ArrayList<>(activityLogs.subList(start, size));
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

        // Initialize and start the 3 doctor worker threads
        doctorWorkers.clear();
        doctorThreads.clear();
        for (Doctor doctor : doctors) {
            DoctorWorker worker = new DoctorWorker(doctor, queue, this);
            doctorWorkers.add(worker);
            Thread t = new Thread(worker, doctor.getName() + "-Thread");
            doctorThreads.add(t);
            t.start();
        }

        log("[SYSTEM] Hospital service active. 3 doctor threads initialized for manual patient treatment.");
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
            if (!waitingPatients.isEmpty()) {
                log("[RECOVERY] Restored " + waitingPatients.size() + " waiting patient(s) into queue.");
            }
        } catch (SQLException e) {
            log("[RECOVERY] Could not restore database records: " + e.getMessage());
        }
    }

    /**
     * Validates and registers a new patient.
     * Enqueues into priority queue and triggers doctor assignment.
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

        // Database persistence with in-memory fallback
        if (DatabaseConnection.isConfigured()) {
            try {
                boolean inserted = patientDAO.insertPatient(patient);
                if (!inserted) {
                    throw new SQLException("Failed to generate database record for patient.");
                }
            } catch (SQLException e) {
                patient.setPatientId(inMemoryIdCounter.incrementAndGet());
                inMemoryPatients.add(patient);
                log("[DATABASE NOTICE] Saved in-memory due to DB error: " + e.getMessage());
            }
        } else {
            patient.setPatientId(inMemoryIdCounter.incrementAndGet());
            inMemoryPatients.add(patient);
        }

        log("[REGISTRATION] Patient registered: " + patient.getName()
                + " [ID: #" + patient.getPatientId() + ", Urgency: " + urgency + "]");

        // Enqueue patient (Producer action)
        queue.addPatient(patient);

        notifyDataChanged();
        return patient;
    }

    /**
     * Completes treatment for a specific doctor manually.
     * Thread-safe and atomic: prevents completing a patient twice or completing an idle doctor.
     *
     * @param doctorId 1, 2, or 3
     * @return summary string of the completed patient if successful, or null if doctor was idle / invalid
     */
    public String completeDoctorTreatmentManually(int doctorId) {
        synchronized (completionLock) {
            Doctor targetDoctor = null;
            DoctorWorker targetWorker = null;

            for (int i = 0; i < doctors.size(); i++) {
                if (doctors.get(i).getDoctorId() == doctorId) {
                    targetDoctor = doctors.get(i);
                    targetWorker = doctorWorkers.get(i);
                    break;
                }
            }

            if (targetDoctor == null || targetWorker == null) {
                return null;
            }

            Patient patient = targetDoctor.getCurrentPatient();
            // Verify doctor is actually busy and has an active patient in treatment
            if (patient == null || targetDoctor.isAvailable()
                    || patient.getStatus() == PatientStatus.COMPLETED) {
                return null; // Doctor is not currently treating anyone, or patient is already completed
            }

            String patientSummary = "#" + patient.getPatientId() + " " + patient.getName();
            log("[MANUAL] Operator completed treatment for " + targetDoctor.getName()
                    + " treating Patient " + patientSummary);

            // Signal worker thread to complete treatment and resume
            targetWorker.signalManualCompletion();

            return patientSummary;
        }
    }

    @Override
    public void onTreatmentStarted(Doctor doctor, Patient patient) {
        if (DatabaseConnection.isConfigured()) {
            try {
                patientDAO.updateTreatmentStarted(patient.getPatientId(), doctor.getName(), patient.getTreatmentStartedAt());
            } catch (SQLException ignored) {}
        }
        log("[DOCTOR] " + doctor.getName() + " started treating " + patient.getName()
                + " (ID: #" + patient.getPatientId() + ", Urgency: " + patient.getUrgency() + ")");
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
        log("[DOCTOR] " + doctor.getName() + " completed treatment for " + patient.getName()
                + " (ID: #" + patient.getPatientId() + ")");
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

    public List<Patient> getAllWaitingPatients() {
        return queue.getAllWaitingPatients();
    }

    public int getInTreatmentCount() {
        int count = 0;
        for (Doctor d : doctors) {
            if (!d.isAvailable() && d.getCurrentPatient() != null) {
                count++;
            }
        }
        return count;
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

        for (DoctorWorker w : doctorWorkers) {
            w.signalManualCompletion();
        }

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
