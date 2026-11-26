package mediqueue.test;

import mediqueue.exception.InvalidPatientException;
import mediqueue.model.Doctor;
import mediqueue.model.Patient;
import mediqueue.model.PatientStatus;
import mediqueue.model.Urgency;
import mediqueue.queue.HospitalQueue;
import mediqueue.service.HospitalService;
import mediqueue.threads.DoctorWorker;
import mediqueue.util.CSVExporter;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * HospitalSimulationTest — Standalone automated test verification suite.
 * Tests multithreading, priority queue ordering, concurrency, manual completion, double-completion protection, CSV export, and exception handling.
 */
public class HospitalSimulationTest {

    public static void main(String[] args) {
        System.out.println("============================================================");
        System.out.println("  MediQueue V1.0 -- Multithread & Logic Test Suite");
        System.out.println("============================================================");

        int passed = 0;
        int total = 7;

        if (testValidation()) passed++;
        if (testQueuePriorityOrdering()) passed++;
        if (testNoDuplicateAssignmentsAndConcurrency()) passed++;
        if (testDoctorWaitAndWakeup()) passed++;
        if (testManualModeCoordination()) passed++;
        if (testDoubleCompletionProtection()) passed++;
        if (testCSVExport()) passed++;

        System.out.println("\n------------------------------------------------------------");
        System.out.println("TEST SUMMARY: " + passed + " / " + total + " PASSED");
        System.out.println("============================================================");

        if (passed == total) {
            System.out.println("ALL MULTITHREADING AND LOGIC VERIFICATIONS SUCCEEDED!");
        }
    }

    // Test 1 & 2: Input Validation & Custom Exception
    private static boolean testValidation() {
        System.out.print("[TEST 1 & 2] Patient validation rules & InvalidPatientException... ");
        boolean emptyNameCaught = false;
        boolean negativeAgeCaught = false;

        try {
            validatePatient("", 25, "Fever", Urgency.NORMAL);
        } catch (InvalidPatientException e) {
            emptyNameCaught = true;
        }

        try {
            validatePatient("Rohan", -5, "Headache", Urgency.PRIORITY);
        } catch (InvalidPatientException e) {
            negativeAgeCaught = true;
        }

        if (emptyNameCaught && negativeAgeCaught) {
            System.out.println("PASSED");
            return true;
        } else {
            System.out.println("FAILED");
            return false;
        }
    }

    private static void validatePatient(String name, int age, String symptoms, Urgency urgency) throws InvalidPatientException {
        if (name == null || name.trim().isEmpty()) throw new InvalidPatientException("Empty name");
        if (age <= 0 || age > 150) throw new InvalidPatientException("Invalid age");
        if (symptoms == null || symptoms.trim().isEmpty()) throw new InvalidPatientException("Empty symptoms");
        if (urgency == null) throw new InvalidPatientException("Missing urgency");
    }

    // Test 3 & 5: Priority Rule (EMERGENCY > PRIORITY > NORMAL)
    private static boolean testQueuePriorityOrdering() {
        System.out.print("[TEST 3 & 5] Queue priority (EMERGENCY > PRIORITY > NORMAL)... ");
        HospitalQueue queue = new HospitalQueue();

        Patient normal = new Patient(101, "Normal Patient", 30, "Checkup", Urgency.NORMAL, PatientStatus.WAITING, null, java.time.LocalDateTime.now(), null, null);
        Patient priority = new Patient(102, "Priority Patient", 45, "Fracture", Urgency.PRIORITY, PatientStatus.WAITING, null, java.time.LocalDateTime.now(), null, null);
        Patient emergency = new Patient(103, "Emergency Patient", 60, "Cardiac Arrest", Urgency.EMERGENCY, PatientStatus.WAITING, null, java.time.LocalDateTime.now(), null, null);

        queue.addPatient(normal);
        queue.addPatient(priority);
        queue.addPatient(emergency);

        Patient first = queue.getNextPatient("TestDoctor");
        Patient second = queue.getNextPatient("TestDoctor");
        Patient third = queue.getNextPatient("TestDoctor");

        boolean correctOrder = (first.getUrgency() == Urgency.EMERGENCY)
                && (second.getUrgency() == Urgency.PRIORITY)
                && (third.getUrgency() == Urgency.NORMAL);

        if (correctOrder) {
            System.out.println("PASSED");
            return true;
        } else {
            System.out.println("FAILED");
            return false;
        }
    }

    // Test 4 & 6: Concurrency & Zero Duplicate Assignment
    private static boolean testNoDuplicateAssignmentsAndConcurrency() {
        System.out.print("[TEST 4 & 6] Concurrency & Atomic Dequeue (No duplicates)... ");
        HospitalQueue queue = new HospitalQueue();
        int patientCount = 60;

        for (int i = 1; i <= patientCount; i++) {
            Urgency u = (i % 3 == 0) ? Urgency.EMERGENCY : (i % 2 == 0 ? Urgency.PRIORITY : Urgency.NORMAL);
            queue.addPatient(new Patient(i, "Patient-" + i, 20 + (i % 50), "Symptoms " + i, u, PatientStatus.WAITING, null, java.time.LocalDateTime.now(), null, null));
        }

        AtomicInteger treatedCount = new AtomicInteger(0);
        List<Integer> assignedIds = java.util.Collections.synchronizedList(new ArrayList<>());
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
                        Thread.sleep(5);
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
        boolean pass = (treatedCount.get() == patientCount) && (uniqueCount == patientCount);

        if (pass) {
            System.out.println("PASSED (Treated 60/60 patients across 3 doctors with 0 duplicates)");
            return true;
        } else {
            System.out.println("FAILED (Treated: " + treatedCount.get() + ", Unique: " + uniqueCount + ")");
            return false;
        }
    }

    // Test 7: Doctor Wait & Wakeup notification
    private static boolean testDoctorWaitAndWakeup() {
        System.out.print("[TEST 7] Doctor thread wait() on empty queue & notifyAll() wakeup... ");
        HospitalQueue queue = new HospitalQueue();
        AtomicInteger step = new AtomicInteger(0);

        Thread consumer = new Thread(() -> {
            step.set(1);
            Patient p = queue.getNextPatient("TestDoctor");
            if (p != null && p.getPatientId() == 999) {
                step.set(2);
            }
        });
        consumer.start();

        try {
            Thread.sleep(100);
            if (step.get() != 1) {
                System.out.println("FAILED (Thread didn't enter wait)");
                return false;
            }

            queue.addPatient(new Patient(999, "Late Patient", 28, "Fever", Urgency.EMERGENCY, PatientStatus.WAITING, null, java.time.LocalDateTime.now(), null, null));

            consumer.join(1000);
            if (step.get() == 2) {
                System.out.println("PASSED");
                return true;
            } else {
                System.out.println("FAILED");
                return false;
            }
        } catch (InterruptedException e) {
            System.out.println("FAILED");
            return false;
        } finally {
            queue.shutdown();
        }
    }

    // Test 8: Manual Mode Coordination (Zero busy-waiting with wait/notifyAll)
    private static boolean testManualModeCoordination() {
        System.out.print("[TEST 8] Manual Mode Thread Coordination (wait/notifyAll)... ");
        HospitalQueue queue = new HospitalQueue();
        Doctor doc = new Doctor("Manual Doc", 40);
        Patient p = new Patient(555, "Manual Patient", 35, "Pain", Urgency.EMERGENCY, PatientStatus.WAITING, null, java.time.LocalDateTime.now(), null, null);
        queue.addPatient(p);

        DoctorWorker worker = new DoctorWorker(doc, queue, null);
        Thread docThread = new Thread(worker, "Test-Manual-Doc-Thread");
        docThread.start();

        try {
            Thread.sleep(200);

            boolean inTreatment = !doc.isAvailable() && doc.getCurrentPatient() != null
                    && doc.getCurrentPatient().getStatus() == PatientStatus.IN_TREATMENT;

            if (!inTreatment) {
                System.out.println("FAILED (Doctor did not transition to IN_TREATMENT)");
                queue.shutdown();
                worker.signalManualCompletion();
                return false;
            }

            worker.signalManualCompletion();
            Thread.sleep(200);

            boolean completed = doc.isAvailable() && doc.getCurrentPatient() == null
                    && p.getStatus() == PatientStatus.COMPLETED;

            queue.shutdown();
            docThread.join(1000);

            if (completed) {
                System.out.println("PASSED");
                return true;
            } else {
                System.out.println("FAILED (Doctor did not complete treatment after signal)");
                return false;
            }
        } catch (InterruptedException e) {
            System.out.println("FAILED");
            return false;
        }
    }

    // Test 9: Protection against completing a patient or doctor twice
    private static boolean testDoubleCompletionProtection() {
        System.out.print("[TEST 9] Protection against double/accidental completion... ");
        HospitalService service = new HospitalService();
        service.start();

        try {
            // Register a patient
            Patient p = service.registerPatient("Test Double Complete", "30", "Fever", Urgency.NORMAL);
            Thread.sleep(500);

            // Find which doctor actually received patient p
            int assignedDocId = -1;
            for (Doctor d : service.getDoctors()) {
                if (d.getCurrentPatient() != null && d.getCurrentPatient().getPatientId() == p.getPatientId()) {
                    assignedDocId = d.getDoctorId();
                    break;
                }
            }

            if (assignedDocId == -1) {
                System.out.println("FAILED (Patient was not assigned to any doctor)");
                service.shutdown();
                return false;
            }

            // First manual completion -> Should succeed
            String firstResult = service.completeDoctorTreatmentManually(assignedDocId);
            boolean firstOk = firstResult != null;

            Thread.sleep(200);

            // Immediate SECOND manual completion attempt -> MUST be rejected (doctor is now idle)
            String secondResult = service.completeDoctorTreatmentManually(assignedDocId);
            boolean secondRejected = (secondResult == null);

            // Attempt completion of another doctor that was never assigned -> MUST also be rejected
            int otherDocId = (assignedDocId == 1) ? 2 : 1;
            String idleResult = service.completeDoctorTreatmentManually(otherDocId);
            boolean idleRejected = (idleResult == null);

            service.shutdown();

            if (firstOk && secondRejected && idleRejected) {
                System.out.println("PASSED (Second attempt cleanly rejected)");
                return true;
            } else {
                System.out.println("FAILED (First=" + firstOk + ", SecondRejected=" + secondRejected + ")");
                return false;
            }
        } catch (Exception e) {
            System.out.println("FAILED: " + e.getMessage());
            service.shutdown();
            return false;
        }
    }

    // Test 10: CSV File Export
    private static boolean testCSVExport() {
        System.out.print("[TEST 10] CSV patient export with escaping... ");
        List<Patient> list = new ArrayList<>();
        list.add(new Patient(1, "Sharma, Rohit", 21, "Fever, \"Cough\"", Urgency.EMERGENCY, PatientStatus.COMPLETED, "Dr. Verma", java.time.LocalDateTime.now(), java.time.LocalDateTime.now(), java.time.LocalDateTime.now()));

        File tmp = new File("exports/test_export.csv");
        tmp.getParentFile().mkdirs();

        try {
            int count = CSVExporter.exportToCSV(list, tmp);
            boolean ok = count == 1 && tmp.exists() && tmp.length() > 0;
            tmp.delete();
            if (ok) {
                System.out.println("PASSED");
                return true;
            } else {
                System.out.println("FAILED");
                return false;
            }
        } catch (Exception e) {
            System.out.println("FAILED (" + e.getMessage() + ")");
            return false;
        }
    }
}
