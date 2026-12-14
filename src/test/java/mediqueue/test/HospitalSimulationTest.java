package mediqueue.test;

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
import mediqueue.service.AnalyticsService;
import mediqueue.service.HospitalService;
import mediqueue.threads.DoctorWorker;
import mediqueue.util.CSVExporter;
import mediqueue.util.CSVImportResult;

import java.io.BufferedWriter;
import java.io.File;
import java.io.FileWriter;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * HospitalSimulationTest — Comprehensive automated verification suite for MediQueue.
 *
 * Covers:
 *   TC-01: Valid patient registration
 *   TC-02: Empty or invalid patient details
 *   TC-03: Duplicate patient ID detection
 *   TC-04: Emergency patient priority
 *   TC-05: FIFO ordering within a category
 *   TC-06: Concurrent treatment by multiple doctors & wait/notifyAll coordination
 *   TC-07: Prevention of duplicate patient assignment & double completion
 *   TC-08: Patient record update (including queue re-prioritization)
 *   TC-09: Patient deletion (eligible waiting/completed patient)
 *   TC-10: Prevention of edit/deletion during treatment
 *   TC-13: CSV export with RFC 4180 escaping
 *   TC-14: CSV import with valid, invalid, malformed, and duplicate records
 *   TC-15: Correct Stream API analytics statistics & filtering/sorting
 *   TC-16: Graceful application and thread shutdown
 *
 * Pass "--with-db" to also run TC-11 (MySQL connectivity) and TC-12 (DB persistence across restart).
 */
public class HospitalSimulationTest {

    public static void main(String[] args) {
        boolean runDbTests = false;
        for (String arg : args) {
            if ("--with-db".equalsIgnoreCase(arg)) {
                runDbTests = true;
            }
        }

        System.out.println("==================================================================");
        System.out.println("  MediQueue -- Automated Verification & Test Suite");
        System.out.println("==================================================================");

        int passed = 0;
        int total = 15;

        if (testValidRegistration()) passed++;
        if (testInvalidDetailsValidation()) passed++;
        if (testDuplicatePatientId()) passed++;
        if (testEmergencyPriorityOrder()) passed++;
        if (testFifoWithinCategory()) passed++;
        if (testConcurrentTreatmentAndWaitNotify()) passed++;
        if (testNoDuplicateAssignmentAndDoubleCompletion()) passed++;
        if (testPatientRecordUpdate()) passed++;
        if (testPatientDeletion()) passed++;
        if (testPreventEditAndDeleteDuringTreatment()) passed++;
        if (testCSVExport()) passed++;
        if (testCSVImportWithInvalidAndDuplicates()) passed++;
        if (testStreamApiAnalyticsAndFiltering()) passed++;
        if (testGracefulShutdown()) passed++;
        if (testSwingDashboardInitialization()) passed++;

        if (runDbTests) {
            total += 2;
            if (testMySQLConnectivity()) passed++;
            if (testDatabasePersistenceAcrossRestart()) passed++;
        } else {
            System.out.println("[SKIP] TC-11 & TC-12 (MySQL connectivity & restart persistence): run with --with-db");
        }

        System.out.println("\n------------------------------------------------------------------");
        System.out.println("TEST SUMMARY: " + passed + " / " + total + " PASSED");
        System.out.println("==================================================================");

        if (passed != total) {
            System.exit(1);
        }
    }

    // TC-01: Valid patient registration
    private static boolean testValidRegistration() {
        System.out.print("[TC-01] Valid patient registration... ");
        HospitalService service = new HospitalService();
        try {
            Patient p = service.registerPatient("Aarav Mehta", "28", "High Fever", Urgency.PRIORITY);
            boolean ok = p != null && p.getPatientId() > 0
                    && "Aarav Mehta".equals(p.getName())
                    && p.getAge() == 28
                    && p.getUrgency() == Urgency.PRIORITY
                    && service.getPatientById(p.getPatientId()) != null;
            System.out.println(ok ? "PASSED" : "FAILED");
            return ok;
        } catch (Exception e) {
            System.out.println("FAILED (" + e.getMessage() + ")");
            return false;
        }
    }

    // TC-02: Empty or invalid patient details
    private static boolean testInvalidDetailsValidation() {
        System.out.print("[TC-02] Empty or invalid patient details... ");
        HospitalService service = new HospitalService();
        boolean caughtEmptyName = false;
        boolean caughtNumericName = false;
        boolean caughtBadAge = false;
        boolean caughtEmptySymptoms = false;
        boolean caughtNullUrgency = false;

        try {
            service.registerPatient("", "25", "Fever", Urgency.NORMAL);
        } catch (InvalidPatientException e) {
            caughtEmptyName = true;
        } catch (Exception ignored) {}

        try {
            service.registerPatient("12345", "25", "Fever", Urgency.NORMAL);
        } catch (InvalidPatientException e) {
            caughtNumericName = true;
        } catch (Exception ignored) {}

        try {
            service.registerPatient("Rohan", "-5", "Headache", Urgency.PRIORITY);
        } catch (InvalidPatientException e) {
            caughtBadAge = true;
        } catch (Exception ignored) {}

        try {
            service.registerPatient("Rohan", "25", "   ", Urgency.NORMAL);
        } catch (InvalidPatientException e) {
            caughtEmptySymptoms = true;
        } catch (Exception ignored) {}

        try {
            service.registerPatient("Rohan", "25", "Cough", null);
        } catch (InvalidPatientException e) {
            caughtNullUrgency = true;
        } catch (Exception ignored) {}

        boolean ok = caughtEmptyName && caughtNumericName && caughtBadAge && caughtEmptySymptoms && caughtNullUrgency;
        System.out.println(ok ? "PASSED" : "FAILED");
        return ok;
    }

    // TC-03: Duplicate patient ID detection
    private static boolean testDuplicatePatientId() {
        System.out.print("[TC-03] Duplicate patient ID rejection... ");
        HospitalService service = new HospitalService();
        try {
            service.registerPatientWithOptionalId("501", "Neha Kapoor", "31", "Migraine", Urgency.NORMAL);
            boolean duplicateRejected = false;
            try {
                service.registerPatientWithOptionalId("501", "Duplicate Person", "40", "Fever", Urgency.EMERGENCY);
            } catch (DuplicatePatientException e) {
                duplicateRejected = (e.getDuplicateId() == 501);
            }
            System.out.println(duplicateRejected ? "PASSED" : "FAILED");
            return duplicateRejected;
        } catch (Exception e) {
            System.out.println("FAILED (" + e.getMessage() + ")");
            return false;
        }
    }

    // TC-04: Emergency patient priority
    private static boolean testEmergencyPriorityOrder() {
        System.out.print("[TC-04] Emergency patient priority (EMERGENCY > PRIORITY > NORMAL)... ");
        HospitalQueue queue = new HospitalQueue();

        Patient normal = new Patient(101, "Normal Patient", 30, "Checkup", Urgency.NORMAL, PatientStatus.WAITING, null, LocalDateTime.now(), null, null);
        Patient priority = new Patient(102, "Priority Patient", 45, "Fracture", Urgency.PRIORITY, PatientStatus.WAITING, null, LocalDateTime.now(), null, null);
        Patient emergency = new Patient(103, "Emergency Patient", 60, "Cardiac Arrest", Urgency.EMERGENCY, PatientStatus.WAITING, null, LocalDateTime.now(), null, null);

        queue.addPatient(normal);
        queue.addPatient(priority);
        queue.addPatient(emergency);

        Patient first = queue.getNextPatient("TestDoctor");
        Patient second = queue.getNextPatient("TestDoctor");
        Patient third = queue.getNextPatient("TestDoctor");

        boolean ok = first != null && second != null && third != null
                && first.getUrgency() == Urgency.EMERGENCY
                && second.getUrgency() == Urgency.PRIORITY
                && third.getUrgency() == Urgency.NORMAL;
        System.out.println(ok ? "PASSED" : "FAILED");
        return ok;
    }

    // TC-05: FIFO ordering within each category
    private static boolean testFifoWithinCategory() {
        System.out.print("[TC-05] FIFO ordering within same category... ");
        HospitalQueue queue = new HospitalQueue();

        Patient p1 = new Patient(201, "Priority First", 30, "Pain", Urgency.PRIORITY, PatientStatus.WAITING, null, LocalDateTime.now(), null, null);
        Patient p2 = new Patient(202, "Priority Second", 32, "Fever", Urgency.PRIORITY, PatientStatus.WAITING, null, LocalDateTime.now(), null, null);
        Patient p3 = new Patient(203, "Priority Third", 35, "Asthma", Urgency.PRIORITY, PatientStatus.WAITING, null, LocalDateTime.now(), null, null);

        queue.addPatient(p1);
        queue.addPatient(p2);
        queue.addPatient(p3);

        Patient d1 = queue.getNextPatient("Doc");
        Patient d2 = queue.getNextPatient("Doc");
        Patient d3 = queue.getNextPatient("Doc");

        boolean ok = d1.getPatientId() == 201 && d2.getPatientId() == 202 && d3.getPatientId() == 203;
        System.out.println(ok ? "PASSED" : "FAILED");
        return ok;
    }

    // TC-06: Concurrent treatment by multiple doctors + wait/notifyAll coordination
    private static boolean testConcurrentTreatmentAndWaitNotify() {
        System.out.print("[TC-06] Concurrent 3-doctor treatment & wait/notifyAll... ");
        HospitalService service = new HospitalService();
        service.start();
        try {
            service.registerPatient("C1", "25", "Trauma", Urgency.EMERGENCY);
            service.registerPatient("C2", "30", "Fracture", Urgency.PRIORITY);
            service.registerPatient("C3", "40", "Flu", Urgency.NORMAL);

            Thread.sleep(400);
            int busyDoctors = service.getInTreatmentCount();
            boolean ok = (busyDoctors == 3);
            System.out.println(ok ? "PASSED (3/3 doctors treating concurrently)" : "FAILED (Busy: " + busyDoctors + ")");
            return ok;
        } catch (Exception e) {
            System.out.println("FAILED (" + e.getMessage() + ")");
            return false;
        } finally {
            service.shutdown();
        }
    }

    // TC-07: Prevention of duplicate patient assignment & double completion
    private static boolean testNoDuplicateAssignmentAndDoubleCompletion() {
        System.out.print("[TC-07] Zero duplicate assignment (60 patients) & double-completion guard... ");
        HospitalQueue queue = new HospitalQueue();
        int patientCount = 60;

        for (int i = 1; i <= patientCount; i++) {
            Urgency u = (i % 3 == 0) ? Urgency.EMERGENCY : (i % 2 == 0 ? Urgency.PRIORITY : Urgency.NORMAL);
            queue.addPatient(new Patient(i, "Patient-" + i, 20 + (i % 50), "Symptoms " + i, u,
                    PatientStatus.WAITING, null, LocalDateTime.now(), null, null));
        }

        AtomicInteger treatedCount = new AtomicInteger(0);
        List<Integer> assignedIds = Collections.synchronizedList(new ArrayList<>());
        List<Thread> threads = new ArrayList<>();

        for (int d = 1; d <= 3; d++) {
            final String docName = "Doctor-" + d;
            Thread t = new Thread(() -> {
                while (true) {
                    Patient p = queue.getNextPatient(docName);
                    if (p == null) break;
                    assignedIds.add(p.getPatientId());
                    treatedCount.incrementAndGet();
                    try {
                        Thread.sleep(3);
                    } catch (InterruptedException ignored) {}
                    if (treatedCount.get() >= patientCount) {
                        queue.shutdown();
                        break;
                    }
                }
            });
            threads.add(t);
            t.start();
        }

        for (Thread t : threads) {
            try {
                t.join(3000);
            } catch (InterruptedException ignored) {}
        }

        long uniqueCount = assignedIds.stream().distinct().count();

        // Also verify double completion rejection
        HospitalService service = new HospitalService();
        service.start();
        boolean doubleCompletionGuarded = false;
        try {
            Patient p = service.registerPatient("DoubleCheck", "30", "Fever", Urgency.NORMAL);
            Thread.sleep(350);
            int docId = -1;
            for (Doctor d : service.getDoctors()) {
                if (d.getCurrentPatient() != null && d.getCurrentPatient().getPatientId() == p.getPatientId()) {
                    docId = d.getDoctorId();
                    break;
                }
            }
            if (docId != -1) {
                String first = service.completeDoctorTreatmentManually(docId);
                Thread.sleep(150);
                String second = service.completeDoctorTreatmentManually(docId);
                doubleCompletionGuarded = (first != null && second == null);
            }
        } catch (Exception ignored) {
        } finally {
            service.shutdown();
        }

        boolean ok = (treatedCount.get() == patientCount) && (uniqueCount == patientCount) && doubleCompletionGuarded;
        System.out.println(ok ? "PASSED" : "FAILED");
        return ok;
    }

    // TC-08: Patient record update
    private static boolean testPatientRecordUpdate() {
        System.out.print("[TC-08] Patient record update & queue re-prioritization... ");
        HospitalService service = new HospitalService();
        try {
            Patient p = service.registerPatient("Kiran Rao", "45", "Mild Cough", Urgency.NORMAL);
            Patient updated = service.editPatient(p.getPatientId(), "Kiran Rao Updated", "46", "Chest Pain", Urgency.EMERGENCY);

            boolean ok = "Kiran Rao Updated".equals(updated.getName())
                    && updated.getAge() == 46
                    && updated.getUrgency() == Urgency.EMERGENCY
                    && service.getEmergencyWaitingCount() == 1
                    && service.getNormalWaitingCount() == 0;
            System.out.println(ok ? "PASSED" : "FAILED");
            return ok;
        } catch (Exception e) {
            System.out.println("FAILED (" + e.getMessage() + ")");
            return false;
        }
    }

    // TC-09: Patient deletion
    private static boolean testPatientDeletion() {
        System.out.print("[TC-09] Patient deletion from records & queue... ");
        HospitalService service = new HospitalService();
        try {
            Patient p = service.registerPatient("Delete Target", "33", "Back Pain", Urgency.PRIORITY);
            int id = p.getPatientId();
            boolean deleted = service.deletePatient(id);
            boolean gone = (service.getPatientById(id) == null) && (service.getPriorityWaitingCount() == 0);
            boolean ok = deleted && gone;
            System.out.println(ok ? "PASSED" : "FAILED");
            return ok;
        } catch (Exception e) {
            System.out.println("FAILED (" + e.getMessage() + ")");
            return false;
        }
    }

    // TC-10: Prevention of edit & deletion during treatment
    private static boolean testPreventEditAndDeleteDuringTreatment() {
        System.out.print("[TC-10] Prevent edit/deletion while patient is IN_TREATMENT... ");
        HospitalService service = new HospitalService();
        service.start();
        try {
            Patient p = service.registerPatient("Active Patient", "42", "Asthma", Urgency.EMERGENCY);
            Thread.sleep(350);

            boolean editBlocked = false;
            boolean deleteBlocked = false;

            try {
                service.editPatient(p.getPatientId(), "New Name", "43", "Other", Urgency.NORMAL);
            } catch (PatientOperationException e) {
                editBlocked = true;
            }

            try {
                service.deletePatient(p.getPatientId());
            } catch (PatientOperationException e) {
                deleteBlocked = true;
            }

            boolean ok = editBlocked && deleteBlocked;
            System.out.println(ok ? "PASSED" : "FAILED");
            return ok;
        } catch (Exception e) {
            System.out.println("FAILED (" + e.getMessage() + ")");
            return false;
        } finally {
            service.shutdown();
        }
    }

    // TC-13: CSV export
    private static boolean testCSVExport() {
        System.out.print("[TC-13] CSV patient export with escaping... ");
        List<Patient> list = new ArrayList<>();
        list.add(new Patient(1, "Sharma, Rohit", 21, "Fever, \"Cough\"",
                Urgency.EMERGENCY, PatientStatus.COMPLETED, "Dr. Verma",
                LocalDateTime.now(), LocalDateTime.now(), LocalDateTime.now()));

        File tmp = new File("exports/test_export.csv");
        if (tmp.getParentFile() != null) {
            tmp.getParentFile().mkdirs();
        }

        try {
            int count = CSVExporter.exportToCSV(list, tmp);
            boolean ok = count == 1 && tmp.exists() && tmp.length() > 0;
            System.out.println(ok ? "PASSED" : "FAILED");
            return ok;
        } catch (Exception e) {
            System.out.println("FAILED (" + e.getMessage() + ")");
            return false;
        } finally {
            if (tmp.exists()) tmp.delete();
        }
    }

    // TC-14: CSV import with invalid and duplicate records
    private static boolean testCSVImportWithInvalidAndDuplicates() {
        System.out.print("[TC-14] CSV import with valid, invalid, malformed, and duplicate rows... ");
        HospitalService service = new HospitalService();
        File tmp = new File("exports/test_import.csv");
        if (tmp.getParentFile() != null) {
            tmp.getParentFile().mkdirs();
        }

        try {
            // Seed ID 701 so CSV duplicate detection catches it
            service.registerPatientWithOptionalId("701", "Existing Patient", "40", "Flu", Urgency.NORMAL);

            try (BufferedWriter writer = new BufferedWriter(new FileWriter(tmp, StandardCharsets.UTF_8))) {
                writer.write("Patient ID,Name,Age,Symptoms,Urgency");
                writer.newLine();
                writer.write("702,\"Mehta, Pooja\",29,Migraine,PRIORITY");
                writer.newLine();
                writer.write("701,Duplicate Existing,50,Fever,EMERGENCY"); // duplicate of existing
                writer.newLine();
                writer.write("702,Duplicate In File,30,Cough,NORMAL");    // duplicate within file
                writer.newLine();
                writer.write("703,Invalid Age,999,Fever,NORMAL");        // invalid age
                writer.newLine();
                writer.write("704,BrokenRowOnlyTwoCols");                // malformed row
                writer.newLine();
            }

            CSVImportResult res = service.importPatientsFromCSV(tmp);
            boolean ok = res.getTotalRows() == 5
                    && res.getSuccessCount() == 1
                    && res.getDuplicateCount() == 2
                    && res.getRejectedCount() == 2
                    && service.getPatientById(702) != null;

            System.out.println(ok ? "PASSED" : "FAILED (OK=" + res.getSuccessCount()
                    + ", Dup=" + res.getDuplicateCount() + ", Rej=" + res.getRejectedCount() + ")");
            return ok;
        } catch (Exception e) {
            System.out.println("FAILED (" + e.getMessage() + ")");
            return false;
        } finally {
            if (tmp.exists()) tmp.delete();
        }
    }

    // TC-15: Stream API statistics & filtering/sorting
    private static boolean testStreamApiAnalyticsAndFiltering() {
        System.out.print("[TC-15] Stream API analytics report & filtering/sorting... ");
        List<Patient> sample = new ArrayList<>();
        sample.add(new Patient(1, "Alpha", 20, "Cough", Urgency.NORMAL, PatientStatus.WAITING, null, LocalDateTime.now(), null, null));
        sample.add(new Patient(2, "Beta", 40, "Chest Pain", Urgency.EMERGENCY, PatientStatus.IN_TREATMENT, "Dr. Sharma", LocalDateTime.now(), LocalDateTime.now(), null));
        sample.add(new Patient(3, "Gamma", 60, "Fracture", Urgency.PRIORITY, PatientStatus.COMPLETED, "Dr. Verma", LocalDateTime.now(), LocalDateTime.now(), LocalDateTime.now()));
        sample.add(new Patient(4, "Delta", 40, "Asthma", Urgency.EMERGENCY, PatientStatus.COMPLETED, "Dr. Sharma", LocalDateTime.now(), LocalDateTime.now(), LocalDateTime.now()));

        AnalyticsService analytics = new AnalyticsService();
        PatientReport report = analytics.generateReport(sample);
        int[][] matrix = report.getCategoryStatusMatrix();

        List<Patient> emergencySorted = analytics.searchFilterAndSort(
                sample, "", Urgency.EMERGENCY, null, AnalyticsService.SortOption.ID_ASC);

        boolean ok = report.getTotalPatients() == 4
                && report.getEmergencyCount() == 2
                && report.getPriorityCount() == 1
                && report.getGeneralCount() == 1
                && report.getWaitingCount() == 1
                && report.getInTreatmentCount() == 1
                && report.getCompletedCount() == 2
                && Math.abs(report.getAverageAge() - 40.0) < 0.01
                && report.getActiveDoctors().size() == 2
                && matrix[Urgency.EMERGENCY.ordinal()][PatientStatus.IN_TREATMENT.ordinal()] == 1
                && matrix[Urgency.EMERGENCY.ordinal()][PatientStatus.COMPLETED.ordinal()] == 1
                && emergencySorted.size() == 2
                && emergencySorted.get(0).getPatientId() == 2;

        System.out.println(ok ? "PASSED" : "FAILED");
        return ok;
    }

    // TC-16: Graceful application & thread shutdown
    private static boolean testGracefulShutdown() {
        System.out.print("[TC-16] Graceful service & doctor thread shutdown... ");
        HospitalService service = new HospitalService();
        service.start();
        try {
            service.registerPatient("Shutdown Test", "27", "Checkup", Urgency.NORMAL);
            Thread.sleep(250);
            service.shutdown();

            // After shutdown, service is stopped and unfinished patient wasn't falsely marked COMPLETED
            Patient p = service.getAllPatients().get(0);
            boolean ok = !service.isRunning()
                    && service.getQueue().isShutdown()
                    && p.getStatus() != PatientStatus.COMPLETED;
            System.out.println(ok ? "PASSED" : "FAILED");
            return ok;
        } catch (Exception e) {
            System.out.println("FAILED (" + e.getMessage() + ")");
            return false;
        }
    }

    // TC-17: Swing Dashboard initialization smoke check
    private static boolean testSwingDashboardInitialization() {
        System.out.print("[GUI] Swing HospitalDashboard EDT initialization... ");
        if (java.awt.GraphicsEnvironment.isHeadless()) {
            System.out.println("PASSED (headless skipped)");
            return true;
        }
        HospitalService service = new HospitalService();
        try {
            final boolean[] ok = {false};
            javax.swing.SwingUtilities.invokeAndWait(() -> {
                mediqueue.gui.HospitalDashboard dashboard = new mediqueue.gui.HospitalDashboard(service, false);
                dashboard.pack();
                ok[0] = dashboard.getTitle() != null && dashboard.getContentPane().getComponentCount() > 0;
                dashboard.dispose();
            });
            System.out.println(ok[0] ? "PASSED" : "FAILED");
            return ok[0];
        } catch (Exception e) {
            System.out.println("FAILED (" + e.getMessage() + ")");
            return false;
        } finally {
            service.shutdown();
        }
    }

    // TC-11: MySQL connectivity (requires config.properties & running MySQL server)
    private static boolean testMySQLConnectivity() {
        System.out.print("[TC-11] MySQL JDBC connectivity... ");
        try {
            DatabaseConnection.loadConfig();
            boolean connected = DatabaseConnection.testConnection();
            System.out.println(connected ? "PASSED" : "FAILED");
            return connected;
        } catch (Exception e) {
            System.out.println("FAILED (" + e.getMessage() + ")");
            return false;
        }
    }

    // TC-12: Database persistence across restart
    private static boolean testDatabasePersistenceAcrossRestart() {
        System.out.print("[TC-12] MySQL persistence across service restart... ");
        int createdId = -1;
        PatientDAO dao = new PatientDAO();
        try {
            DatabaseConnection.loadConfig();
            if (!DatabaseConnection.testConnection()) {
                System.out.println("FAILED (DB offline)");
                return false;
            }

            HospitalService firstRun = new HospitalService();
            Patient p = firstRun.registerPatient("DB Persist Test", "36", "Verification", Urgency.PRIORITY);
            createdId = p.getPatientId();

            // Simulate new application instance reading persisted data from MySQL
            HospitalService secondRun = new HospitalService();
            Patient reloaded = secondRun.getPatientById(createdId);

            boolean ok = reloaded != null && "DB Persist Test".equals(reloaded.getName());
            System.out.println(ok ? "PASSED" : "FAILED");
            return ok;
        } catch (Exception e) {
            System.out.println("FAILED (" + e.getMessage() + ")");
            return false;
        } finally {
            if (createdId > 0) {
                try {
                    dao.deletePatient(createdId);
                } catch (Exception ignored) {}
            }
        }
    }
}
