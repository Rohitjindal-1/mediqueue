package mediqueue.service;

import mediqueue.database.DatabaseConnection;
import mediqueue.database.PatientDAO;
import mediqueue.exception.DuplicatePatientException;
import mediqueue.exception.InvalidPatientException;
import mediqueue.exception.PatientOperationException;
import mediqueue.model.Doctor;
import mediqueue.model.Patient;
import mediqueue.model.PatientReport;
import mediqueue.model.PatientStatus;
import mediqueue.model.Urgency;
import mediqueue.queue.HospitalQueue;
import mediqueue.threads.DoctorWorker;
import mediqueue.util.CSVImportResult;
import mediqueue.util.CSVImporter;

import java.io.File;
import java.io.IOException;
import java.sql.SQLException;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * HospitalService — Central controller connecting Queue, Database, Multithreading, Analytics, and UI.
 *
 * Demonstrates:
 *   - Service layer architecture
 *   - Thread lifecycle & coordination (start, join, interrupt)
 *   - Collections: HashMap for O(1) patient ID lookup, HashSet for duplicate detection, ArrayList for records
 *   - Safe synchronized access between UI/CLI operations, DAO persistence, and Doctor threads
 */
public class HospitalService implements DoctorWorker.DoctorUpdateListener {

    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm:ss");

    private final HospitalQueue queue;
    private final PatientDAO patientDAO;
    private final AnalyticsService analyticsService;
    private final List<Doctor> doctors;
    private final List<DoctorWorker> doctorWorkers;
    private final List<Thread> doctorThreads;
    private final List<ServiceUpdateListener> updateListeners;

    private final List<Patient> inMemoryPatients;
    private final Map<Integer, Patient> patientMap;
    private final Set<Integer> patientIdSet;
    private final Object dataLock = new Object();

    private final AtomicInteger inMemoryIdCounter;
    private final List<String> activityLogs;
    private final AtomicBoolean running = new AtomicBoolean(false);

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
        this.analyticsService = new AnalyticsService();
        this.doctors = new ArrayList<>();
        this.doctorWorkers = new ArrayList<>();
        this.doctorThreads = new ArrayList<>();
        this.updateListeners = new CopyOnWriteArrayList<>();
        this.inMemoryPatients = Collections.synchronizedList(new ArrayList<>());
        this.patientMap = new HashMap<>();
        this.patientIdSet = new HashSet<>();
        this.inMemoryIdCounter = new AtomicInteger(100);
        this.activityLogs = Collections.synchronizedList(new ArrayList<>());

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
     */
    public void log(String message) {
        String timestamp = LocalTime.now().format(TIME_FORMAT);
        String formatted = "[" + timestamp + "] " + message;
        synchronized (activityLogs) {
            activityLogs.add(formatted);
            if (activityLogs.size() > 200) {
                activityLogs.remove(0);
            }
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
        if (!running.compareAndSet(false, true)) {
            return;
        }

        if (DatabaseConnection.isConfigured()) {
            recoverPreviousSession();
        }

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

            List<Patient> allPatients = patientDAO.getAllPatients();
            syncIndexWithList(allPatients);

            List<Patient> waitingPatients = patientDAO.getPatientsByStatus(PatientStatus.WAITING);
            waitingPatients.sort(Comparator.comparing(Patient::getRegisteredAt)
                    .thenComparingInt(Patient::getPatientId));

            for (Patient p : waitingPatients) {
                synchronized (dataLock) {
                    patientMap.put(p.getPatientId(), p);
                    patientIdSet.add(p.getPatientId());
                }
                queue.addPatient(p);
            }
            if (!waitingPatients.isEmpty()) {
                log("[RECOVERY] Restored " + waitingPatients.size() + " waiting patient(s) into queue.");
            }
        } catch (SQLException e) {
            log("[RECOVERY] Could not restore database records: " + e.getMessage());
        }
    }

    private void syncIndexWithList(List<Patient> patients) {
        synchronized (dataLock) {
            int maxId = inMemoryIdCounter.get();
            for (Patient p : patients) {
                patientMap.put(p.getPatientId(), p);
                patientIdSet.add(p.getPatientId());
                if (p.getPatientId() > maxId) {
                    maxId = p.getPatientId();
                }
            }
            inMemoryIdCounter.set(maxId);
        }
    }

    /**
     * Validates and registers a new patient with an auto-generated ID.
     */
    public Patient registerPatient(String name, String ageText, String symptoms, Urgency urgency)
            throws InvalidPatientException, SQLException {
        try {
            return registerPatientWithOptionalId(null, name, ageText, symptoms, urgency);
        } catch (DuplicatePatientException e) {
            throw new InvalidPatientException(e.getMessage());
        }
    }

    /**
     * Validates and registers a new patient, supporting an optional explicit Patient ID.
     * Throws DuplicatePatientException if the explicit ID already exists.
     */
    public Patient registerPatientWithOptionalId(String idText, String name, String ageText,
                                                 String symptoms, Urgency urgency)
            throws InvalidPatientException, DuplicatePatientException, SQLException {

        Integer requestedId = parseOptionalId(idText);
        int age = validatePatientInputs(name, ageText, symptoms, urgency);

        if (requestedId != null) {
            checkDuplicateId(requestedId);
        }

        Patient patient = new Patient(name.trim(), age, symptoms.trim(), urgency);
        if (requestedId != null) {
            patient.setPatientId(requestedId);
        }

        persistNewPatient(patient);

        log("[REGISTRATION] Patient registered: " + patient.getName()
                + " [ID: #" + patient.getPatientId() + ", Urgency: " + urgency + "]");

        queue.addPatient(patient);
        notifyDataChanged();
        return patient;
    }

    private Integer parseOptionalId(String idText) throws InvalidPatientException {
        if (idText == null || idText.trim().isEmpty()) {
            return null;
        }
        try {
            int id = Integer.parseInt(idText.trim());
            if (id <= 0) {
                throw new InvalidPatientException("Patient ID must be a positive integer.");
            }
            return Integer.valueOf(id);
        } catch (NumberFormatException e) {
            throw new InvalidPatientException("Patient ID must be a valid integer number.");
        }
    }

    private int validatePatientInputs(String name, String ageText, String symptoms, Urgency urgency)
            throws InvalidPatientException {
        if (name == null || name.trim().isEmpty()) {
            throw new InvalidPatientException("Patient name cannot be empty.");
        }
        String trimmedName = name.trim();
        if (trimmedName.length() > 100) {
            throw new InvalidPatientException("Patient name cannot exceed 100 characters.");
        }
        if (!trimmedName.matches(".*[a-zA-Z].*")) {
            throw new InvalidPatientException("Patient name must contain alphabetic characters.");
        }
        if (symptoms == null || symptoms.trim().isEmpty()) {
            throw new InvalidPatientException("Symptoms description cannot be empty.");
        }
        if (symptoms.trim().length() > 500) {
            throw new InvalidPatientException("Symptoms description cannot exceed 500 characters.");
        }
        if (urgency == null) {
            throw new InvalidPatientException("Please select an urgency category.");
        }
        if (ageText == null || ageText.trim().isEmpty()) {
            throw new InvalidPatientException("Age cannot be empty.");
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
        return age;
    }

    private void checkDuplicateId(int patientId) throws DuplicatePatientException, SQLException {
        synchronized (dataLock) {
            if (patientIdSet.contains(patientId) || patientMap.containsKey(patientId)) {
                throw new DuplicatePatientException(patientId,
                        "Duplicate Patient ID #" + patientId + ": a patient with this ID already exists.");
            }
        }
        if (DatabaseConnection.isConfigured() && patientDAO.existsById(patientId)) {
            throw new DuplicatePatientException(patientId,
                    "Duplicate Patient ID #" + patientId + ": already exists in database.");
        }
    }

    private void persistNewPatient(Patient patient) {
        if (DatabaseConnection.isConfigured()) {
            try {
                boolean inserted = patientDAO.insertPatient(patient);
                if (!inserted) {
                    throw new SQLException("Failed to generate database record for patient.");
                }
                synchronized (dataLock) {
                    patientMap.put(patient.getPatientId(), patient);
                    patientIdSet.add(patient.getPatientId());
                    if (patient.getPatientId() > inMemoryIdCounter.get()) {
                        inMemoryIdCounter.set(patient.getPatientId());
                    }
                }
                return;
            } catch (SQLException e) {
                log("[DATABASE NOTICE] Saved in-memory due to DB error: " + e.getMessage());
            }
        }

        if (patient.getPatientId() <= 0) {
            int nextId;
            synchronized (dataLock) {
                do {
                    nextId = inMemoryIdCounter.incrementAndGet();
                } while (patientIdSet.contains(nextId));
            }
            patient.setPatientId(nextId);
        }
        synchronized (dataLock) {
            inMemoryPatients.add(patient);
            patientMap.put(patient.getPatientId(), patient);
            patientIdSet.add(patient.getPatientId());
        }
    }

    /**
     * Updates an existing patient's details.
     * Prevents editing while the patient is currently undergoing treatment.
     */
    public Patient editPatient(int patientId, String newName, String ageText,
                               String newSymptoms, Urgency newUrgency)
            throws InvalidPatientException, SQLException {

        int age = validatePatientInputs(newName, ageText, newSymptoms, newUrgency);
        String cleanName = newName.trim();
        String cleanSymptoms = newSymptoms.trim();

        synchronized (queue) {
            Patient target = getPatientByIdInternal(patientId);
            if (target == null) {
                throw new PatientOperationException("Patient #" + patientId + " was not found.");
            }
            if (isPatientUnderTreatment(patientId, target)) {
                throw new PatientOperationException(
                        "Cannot edit Patient #" + patientId + " (" + target.getName()
                        + ") while they are currently undergoing treatment.");
            }

            if (DatabaseConnection.isConfigured()) {
                boolean updated = patientDAO.updatePatientDetails(patientId, cleanName, age, cleanSymptoms, newUrgency);
                if (!updated) {
                    throw new PatientOperationException(
                            "Patient #" + patientId + " could not be updated (may be in treatment or removed).");
                }
            }

            if (target.getStatus() == PatientStatus.WAITING) {
                queue.updateWaitingPatient(patientId, cleanName, age, cleanSymptoms, newUrgency);
            }

            target.setName(cleanName);
            target.setAge(age);
            target.setSymptoms(cleanSymptoms);
            target.setUrgency(newUrgency);

            synchronized (dataLock) {
                patientMap.put(patientId, target);
            }

            log("[UPDATE] Updated Patient #" + patientId + " (" + cleanName + ", " + newUrgency + ").");
            notifyDataChanged();
            return target;
        }
    }

    /**
     * Deletes an eligible patient record.
     * Prevents deleting patients currently undergoing treatment.
     */
    public boolean deletePatient(int patientId) throws SQLException {
        synchronized (queue) {
            Patient target = getPatientByIdInternal(patientId);
            if (target == null) {
                throw new PatientOperationException("Patient #" + patientId + " was not found.");
            }
            if (isPatientUnderTreatment(patientId, target)) {
                throw new PatientOperationException(
                        "Cannot delete Patient #" + patientId + " (" + target.getName()
                        + ") because they are currently undergoing treatment.");
            }

            if (DatabaseConnection.isConfigured()) {
                boolean deleted = patientDAO.deletePatient(patientId);
                if (!deleted) {
                    throw new PatientOperationException(
                            "Patient #" + patientId + " could not be deleted (may be in treatment or missing).");
                }
            }

            if (target.getStatus() == PatientStatus.WAITING) {
                queue.removePatientById(patientId);
            }

            synchronized (dataLock) {
                inMemoryPatients.removeIf(p -> p.getPatientId() == patientId);
                patientMap.remove(patientId);
                patientIdSet.remove(patientId);
            }

            log("[DELETE] Deleted Patient #" + patientId + " (" + target.getName() + ").");
            notifyDataChanged();
            return true;
        }
    }

    private boolean isPatientUnderTreatment(int patientId, Patient target) {
        if (target.getStatus() == PatientStatus.IN_TREATMENT) {
            return true;
        }
        for (Doctor d : doctors) {
            Patient cp = d.getCurrentPatient();
            if (cp != null && cp.getPatientId() == patientId) {
                return true;
            }
        }
        return false;
    }

    /**
     * Fast O(1) lookup using HashMap, falling back to DB if not yet cached.
     */
    public Patient getPatientById(int patientId) {
        synchronized (dataLock) {
            if (patientMap.containsKey(patientId)) {
                return patientMap.get(patientId);
            }
        }
        if (DatabaseConnection.isConfigured()) {
            try {
                Patient fromDb = patientDAO.getPatientById(patientId);
                if (fromDb != null) {
                    synchronized (dataLock) {
                        patientMap.put(patientId, fromDb);
                        patientIdSet.add(patientId);
                    }
                    return fromDb;
                }
            } catch (SQLException e) {
                log("[DATABASE ERROR] Failed lookup for Patient #" + patientId + ": " + e.getMessage());
            }
        }
        return null;
    }

    private Patient getPatientByIdInternal(int patientId) throws SQLException {
        synchronized (dataLock) {
            Patient cached = patientMap.get(patientId);
            if (cached != null) {
                return cached;
            }
        }
        if (DatabaseConnection.isConfigured()) {
            Patient fromDb = patientDAO.getPatientById(patientId);
            if (fromDb != null) {
                synchronized (dataLock) {
                    patientMap.put(patientId, fromDb);
                    patientIdSet.add(patientId);
                }
            }
            return fromDb;
        }
        return null;
    }

    /**
     * Imports validated patient records from a CSV file using CSVImporter.
     */
    public CSVImportResult importPatientsFromCSV(File file) throws IOException {
        // Ensure HashSet includes latest database IDs before validating duplicates
        getAllPatients();

        Set<Integer> existingIdsSnapshot;
        synchronized (dataLock) {
            existingIdsSnapshot = new HashSet<>(patientIdSet);
        }

        CSVImportResult parsed = CSVImporter.parsePatientsFromCSV(file, existingIdsSnapshot);

        List<Patient> actuallyInserted = new ArrayList<>();
        List<String> allErrors = new ArrayList<>(parsed.getErrorMessages());
        int dbDuplicates = 0;

        for (Patient p : parsed.getImportedPatients()) {
            if (p.getPatientId() > 0) {
                boolean alreadyExists;
                synchronized (dataLock) {
                    alreadyExists = patientIdSet.contains(p.getPatientId());
                }
                if (alreadyExists) {
                    dbDuplicates++;
                    allErrors.add("Skipped duplicate ID #" + p.getPatientId() + " (" + p.getName() + ")");
                    continue;
                }
            }

            persistNewPatient(p);
            actuallyInserted.add(p);

            if (p.getStatus() == PatientStatus.WAITING) {
                queue.addPatient(p);
            }
        }

        CSVImportResult finalResult = new CSVImportResult(
                parsed.getTotalRows(),
                actuallyInserted.size(),
                parsed.getRejectedCount(),
                parsed.getDuplicateCount() + dbDuplicates,
                actuallyInserted,
                allErrors
        );

        log("[IMPORT] CSV import finished: " + finalResult.getSuccessCount() + " imported, "
                + finalResult.getDuplicateCount() + " duplicate(s), "
                + finalResult.getRejectedCount() + " rejected.");

        if (!actuallyInserted.isEmpty()) {
            notifyDataChanged();
        }
        return finalResult;
    }

    /**
     * Completes treatment for a specific doctor manually.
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
            if (patient == null || targetDoctor.isAvailable()
                    || patient.getStatus() == PatientStatus.COMPLETED) {
                return null;
            }

            String patientSummary = "#" + patient.getPatientId() + " " + patient.getName();
            log("[MANUAL] Operator completed treatment for " + targetDoctor.getName()
                    + " treating Patient " + patientSummary);

            targetWorker.signalManualCompletion();
            return patientSummary;
        }
    }

    @Override
    public void onTreatmentStarted(Doctor doctor, Patient patient) {
        if (DatabaseConnection.isConfigured()) {
            try {
                patientDAO.updateTreatmentStarted(patient.getPatientId(), doctor.getName(), patient.getTreatmentStartedAt());
            } catch (SQLException e) {
                log("[DATABASE ERROR] Could not update treatment start for #" + patient.getPatientId() + ": " + e.getMessage());
            }
        }
        synchronized (dataLock) {
            patientMap.put(patient.getPatientId(), patient);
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
            } catch (SQLException e) {
                log("[DATABASE ERROR] Could not update treatment completion for #" + patient.getPatientId() + ": " + e.getMessage());
            }
        }
        synchronized (dataLock) {
            patientMap.put(patient.getPatientId(), patient);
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
                syncIndexWithList(dbList);
                return dbList;
            } catch (SQLException e) {
                log("[DATABASE ERROR] Failed to fetch patients from DB: " + e.getMessage());
            }
        }
        synchronized (inMemoryPatients) {
            List<Patient> copy = new ArrayList<>(inMemoryPatients);
            copy.sort((p1, p2) -> p2.getRegisteredAt().compareTo(p1.getRegisteredAt()));
            return copy;
        }
    }

    public List<Patient> searchPatients(String query) {
        return analyticsService.searchFilterAndSort(
                getAllPatients(), query, null, null, AnalyticsService.SortOption.NEWEST_FIRST
        );
    }

    public List<Patient> searchAndFilterPatients(String query,
                                                 Urgency urgencyFilter,
                                                 PatientStatus statusFilter,
                                                 AnalyticsService.SortOption sortOption) {
        return analyticsService.searchFilterAndSort(
                getAllPatients(), query, urgencyFilter, statusFilter, sortOption
        );
    }

    public PatientReport generateAnalyticsReport() {
        return analyticsService.generateReport(getAllPatients());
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

    public List<Patient> getEmergencyWaitingPatients() {
        return queue.getEmergencyQueueList();
    }

    public List<Patient> getPriorityWaitingPatients() {
        return queue.getPriorityQueueList();
    }

    public List<Patient> getNormalWaitingPatients() {
        return queue.getNormalQueueList();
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

    public boolean isRunning() {
        return running.get();
    }

    public void shutdown() {
        if (!running.compareAndSet(true, false)) {
            return;
        }

        log("[SHUTDOWN] Shutting down hospital service...");
        queue.shutdown();

        for (DoctorWorker w : doctorWorkers) {
            w.signalShutdown();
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
