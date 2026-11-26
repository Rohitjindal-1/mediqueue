package mediqueue.cli;

import mediqueue.exception.InvalidPatientException;
import mediqueue.model.Doctor;
import mediqueue.model.Patient;
import mediqueue.model.Urgency;
import mediqueue.service.HospitalService;
import mediqueue.util.CSVExporter;

import java.io.File;
import java.sql.SQLException;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Scanner;

/**
 * HospitalCLI — Professional Terminal Interface for MediQueue V1.0.
 *
 * Highlights:
 *   - Direct startup into main menu without mode selection prompts
 *   - Clean ASCII formatting (no emojis or unsupported Unicode symbols)
 *   - Complete Patient Treatment (Option 8) with confirmation prompt
 *   - Atomic thread coordination with zero busy-waiting
 *   - Live queue, doctor, and patient tables
 *   - Background logging buffered safely to avoid console collisions
 */
public class HospitalCLI {

    private final HospitalService service;
    private final boolean dbConnected;
    private final Scanner scanner;
    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("HH:mm:ss");

    public HospitalCLI(HospitalService service, boolean dbConnected) {
        this.service = service;
        this.dbConnected = dbConnected;
        this.scanner = new Scanner(System.in);
    }

    public void start() {
        printBanner();

        // Start background doctor threads immediately
        service.start();

        System.out.println("[INIT] Connected to MySQL: " + (dbConnected ? "YES (mediqueue_db)" : "NO (In-Memory Fallback)"));
        System.out.println("[INIT] 3 Doctor threads initialized (Dr. Sharma, Dr. Verma, Dr. Patel).");
        System.out.println("[INIT] Manual treatment workflow active. Ready for patient management.\n");

        boolean running = true;
        while (running) {
            printMenu();
            System.out.print("Enter your choice (1-9): ");
            String input = scanner.nextLine().trim();

            switch (input) {
                case "1":
                    handleRegisterPatient();
                    break;
                case "2":
                    displayQueueStatus();
                    break;
                case "3":
                    displayDoctorStatus();
                    break;
                case "4":
                    displayAllPatients();
                    break;
                case "5":
                    handleSearch();
                    break;
                case "6":
                    handleExportCSV();
                    break;
                case "7":
                    handleQueueSimulation();
                    break;
                case "8":
                    handleManualCompletion();
                    break;
                case "9":
                    running = false;
                    System.out.println("\n[SYSTEM] Shutting down doctor threads gracefully...");
                    service.shutdown();
                    System.out.println("[SYSTEM] MediQueue V1.0 terminated successfully.\n");
                    System.exit(0);
                    break;
                default:
                    System.out.println("\n[ERROR] Invalid choice. Please enter a number between 1 and 9.");
            }

            try {
                Thread.sleep(300);
            } catch (InterruptedException ignored) {}
        }
    }

    private void printBanner() {
        System.out.println();
        System.out.println("========================================================================");
        System.out.println("     MediQueue V1.0 -- Hospital Emergency & Queue Management System     ");
        System.out.println("                Prioritize Care. Optimize Queues.                       ");
        System.out.println("========================================================================");
        System.out.println("Database Status : " + (dbConnected ? "CONNECTED (MySQL mediqueue_db)" : "OFFLINE (In-Memory Fallback Mode)"));
        System.out.println("Active Doctors  : Dr. Sharma (Doc 1), Dr. Verma (Doc 2), Dr. Patel (Doc 3)");
        System.out.println("Workflow Mode   : Operator-Driven Manual Patient Treatment");
        System.out.println("========================================================================");
    }

    private void printMenu() {
        System.out.println("\n======================== MAIN MENU ========================");
        System.out.println("  [1] Register New Patient");
        System.out.println("  [2] View Waiting Queues and Summary");
        System.out.println("  [3] View Live Doctor Status");
        System.out.println("  [4] View All Patient Records and Treatment History");
        System.out.println("  [5] Search Patient by Name or ID");
        System.out.println("  [6] Export Patient Records to CSV");
        System.out.println("  [7] Run Queue Simulation");
        System.out.println("  [8] Complete Patient Treatment");
        System.out.println("  [9] Exit Application");
        System.out.println("===========================================================");
    }

    private void handleRegisterPatient() {
        System.out.println("\n--- [1] Register New Patient ---");
        try {
            System.out.print("Enter Patient Name: ");
            String name = scanner.nextLine().trim();

            System.out.print("Enter Age: ");
            String age = scanner.nextLine().trim();

            System.out.print("Enter Symptoms: ");
            String symptoms = scanner.nextLine().trim();

            System.out.println("Select Urgency Category:");
            System.out.println("  1. EMERGENCY (Immediate Attention)");
            System.out.println("  2. PRIORITY  (Urgent Care)");
            System.out.println("  3. NORMAL    (General Checkup)");
            System.out.print("Choice (1-3): ");
            String uChoice = scanner.nextLine().trim();

            Urgency urgency;
            if ("1".equals(uChoice)) urgency = Urgency.EMERGENCY;
            else if ("2".equals(uChoice)) urgency = Urgency.PRIORITY;
            else urgency = Urgency.NORMAL;

            Patient p = service.registerPatient(name, age, symptoms, urgency);
            System.out.println("\n[OK] Patient Registered Successfully!");
            System.out.println("     Patient ID : #" + p.getPatientId());
            System.out.println("     Name       : " + p.getName());
            System.out.println("     Urgency    : " + p.getUrgency());
            System.out.println("     Status     : " + p.getStatus().getDisplayName());
            System.out.println("     Queue      : Enqueued into " + p.getUrgency() + " Queue.");
            System.out.println("     Doctor     : Assigned to on-duty physician or queued for triage.\n");

        } catch (InvalidPatientException e) {
            System.out.println("\n[VALIDATION ERROR] " + e.getMessage());
        } catch (SQLException e) {
            System.out.println("\n[DATABASE ERROR] " + e.getMessage());
        }
    }

    private void displayQueueStatus() {
        System.out.println("\n--- [2] Live Waiting Queue Summary ---");
        System.out.println("+------------------------------------+---------------+");
        System.out.println("| Queue / Facility Category          | Patient Count |");
        System.out.println("+------------------------------------+---------------+");
        System.out.printf("| [EMERGENCY] Waiting in Queue       | %-13d |\n", service.getEmergencyWaitingCount());
        System.out.printf("| [PRIORITY]  Waiting in Queue       | %-13d |\n", service.getPriorityWaitingCount());
        System.out.printf("| [NORMAL]    Waiting in Queue       | %-13d |\n", service.getNormalWaitingCount());
        System.out.printf("| [IN_TREATMENT] Currently Treated   | %-13s |\n", service.getInTreatmentCount() + " / 3 Doctors");
        System.out.printf("| [COMPLETED] Total Finished         | %-13d |\n", service.getCompletedCount());
        System.out.println("+------------------------------------+---------------+");
        System.out.println("Priority Protocol: EMERGENCY > PRIORITY > NORMAL (FIFO per queue)\n");

        List<Patient> waitingPatients = service.getAllWaitingPatients();
        if (!waitingPatients.isEmpty()) {
            System.out.println("Patients Currently Waiting in Queue:");
            System.out.println("+-----+----------------------+-----+-------------+---------------+---------------------+");
            System.out.println("| ID  | Patient Name         | Age | Urgency     | Position      | Registered At       |");
            System.out.println("+-----+----------------------+-----+-------------+---------------+---------------------+");
            int pos = 1;
            for (Patient p : waitingPatients) {
                String regTime = p.getRegisteredAt() != null ? p.getRegisteredAt().format(DateTimeFormatter.ofPattern("HH:mm:ss")) : "--";
                String posLabel = (pos == 1) ? "NEXT IN LINE" : ("Queue Pos #" + pos);
                System.out.printf("| %-3d | %-20s | %-3d | %-11s | %-13s | %-19s |\n",
                        p.getPatientId(),
                        truncate(p.getName(), 20),
                        p.getAge(),
                        p.getUrgency(),
                        posLabel,
                        regTime);
                pos++;
            }
            System.out.println("+-----+----------------------+-----+-------------+---------------+---------------------+\n");
        } else {
            // No patients waiting in the queue buffer
            int busyDocs = service.getInTreatmentCount();
            if (busyDocs > 0) {
                System.out.println("[NOTE] 0 patients waiting in queue.");
                System.out.println("All active patients have been dispatched to doctors for treatment:");
                for (Doctor d : service.getDoctors()) {
                    if (!d.isAvailable() && d.getCurrentPatient() != null) {
                        Patient cp = d.getCurrentPatient();
                        System.out.println("  * " + d.getName() + " -> Patient #" + cp.getPatientId()
                                + " " + cp.getName() + " [" + cp.getUrgency() + "]");
                    } else {
                        System.out.println("  * " + d.getName() + " -> AVAILABLE (Idle)");
                    }
                }
                System.out.println("\n[FACILITY NOTICE] All 3 on-duty physicians are currently engaged with patients.");
                System.out.println("Subsequent admissions are placed in their respective triage queues according to");
                System.out.println("urgency (Emergency > Priority > Normal).\n");
            } else {
                System.out.println("[NOTE] The waiting queue is currently empty.");
                System.out.println("All 3 doctors are AVAILABLE and waiting for patients.");
                System.out.println("Register patients via Option 1, or run Option 7 to simulate an incoming patient load.\n");
            }
        }
    }

    private void displayDoctorStatus() {
        System.out.println("\n--- [3] Live Doctor Thread Status ---");
        List<Doctor> doctors = service.getDoctors();
        System.out.println("+----+-------------------------+----------------------+------------------------------------+");
        System.out.println("| ID | Doctor Name             | Status               | Current Assignment                 |");
        System.out.println("+----+-------------------------+----------------------+------------------------------------+");
        for (Doctor doc : doctors) {
            String status = doc.isAvailable() ? "AVAILABLE (Waiting)" : "TREATING PATIENT";
            String assignment = "AVAILABLE (Awaiting assignment)";
            if (doc.getCurrentPatient() != null) {
                Patient p = doc.getCurrentPatient();
                assignment = "#" + p.getPatientId() + " " + p.getName() + " [" + p.getUrgency() + "]";
            }
            System.out.printf("| %-2d | %-23s | %-20s | %-34s |\n",
                    doc.getDoctorId(), doc.getName(), status, assignment);
        }
        System.out.println("+----+-------------------------+----------------------+------------------------------------+");

        // Display recent activity logs from buffer
        List<String> recentLogs = service.getRecentActivityLogs(5);
        if (!recentLogs.isEmpty()) {
            System.out.println("\nRecent Activity Events:");
            for (String logEntry : recentLogs) {
                System.out.println("  " + logEntry);
            }
        }
        System.out.println();
    }

    private void displayAllPatients() {
        System.out.println("\n--- [4] Patient Records & Treatment History ---");
        List<Patient> patients = service.getAllPatients();
        renderPatientTable(patients);
    }

    private void handleSearch() {
        System.out.println("\n--- [5] Search Patient Records ---");
        System.out.print("Enter Patient Name or ID to search: ");
        String q = scanner.nextLine().trim();
        List<Patient> results = service.searchPatients(q);
        System.out.println("\nSearch Results (" + results.size() + " matches):");
        renderPatientTable(results);
    }

    private void renderPatientTable(List<Patient> list) {
        if (list == null || list.isEmpty()) {
            System.out.println("No patient records found.\n");
            return;
        }

        System.out.println("+-----+----------------------+-----+-------------+---------------+-------------------------+");
        System.out.println("| ID  | Patient Name         | Age | Urgency     | Status        | Assigned Doctor         |");
        System.out.println("+-----+----------------------+-----+-------------+---------------+-------------------------+");
        for (Patient p : list) {
            String doc = p.getAssignedDoctor() != null ? p.getAssignedDoctor() : "--";
            System.out.printf("| %-3d | %-20s | %-3d | %-11s | %-13s | %-23s |\n",
                    p.getPatientId(),
                    truncate(p.getName(), 20),
                    p.getAge(),
                    p.getUrgency(),
                    p.getStatus().getDisplayName(),
                    truncate(doc, 23));
        }
        System.out.println("+-----+----------------------+-----+-------------+---------------+-------------------------+\n");
    }

    private void handleExportCSV() {
        System.out.println("\n--- [6] Export Patient Records to CSV ---");
        File dir = new File("exports");
        if (!dir.exists()) dir.mkdirs();

        File file = new File(dir, "mediqueue_patients_" + System.currentTimeMillis() + ".csv");
        try {
            List<Patient> list = service.getAllPatients();
            int count = CSVExporter.exportToCSV(list, file);
            System.out.println("[OK] Successfully exported " + count + " records to CSV:");
            System.out.println("     Path: " + file.getAbsolutePath() + "\n");
        } catch (Exception e) {
            System.out.println("[ERROR] CSV export failed: " + e.getMessage() + "\n");
        }
    }

    /**
     * Option 7: Queue Management Simulation
     * Simulates an incoming patient surge across multiple triage categories.
     * Engages available physicians and demonstrates priority-based queueing (Emergency > Priority > Normal).
     * Seamlessly integrates with the manual treatment workflow without blocking.
     */
    private void handleQueueSimulation() {
        System.out.println("\n========================================================================");
        System.out.println("             QUEUE MANAGEMENT SIMULATION: Patient Influx Load           ");
        System.out.println("========================================================================");

        try {
            System.out.println("\n[SIMULATION START] Processing realistic multi-urgency patient admissions...");

            String[][] surgePatients = {
                {"Rajesh Kumar", "52", "Acute Chest Tightness", "EMERGENCY"},
                {"Sunita Sharma", "41", "Severe Abdominal Pain", "PRIORITY"},
                {"Amit Patel", "29", "Seasonal Viral Symptoms", "NORMAL"},
                {"Priya Verma", "34", "Sudden Dyspnea / Asthma", "EMERGENCY"},
                {"Vikas Malhotra", "63", "Deep Hand Laceration", "PRIORITY"},
                {"Ananya Iyer", "22", "Sprained Ankle / Swelling", "NORMAL"}
            };

            for (String[] entry : surgePatients) {
                String name = entry[0];
                String age = entry[1];
                String symptoms = entry[2];
                Urgency urg = Urgency.valueOf(entry[3]);

                Patient p = service.registerPatient(name, age, symptoms, urg);
                System.out.printf("  * Registered: %-16s [Age: %2s] [%-9s] -> ID #%-3d\n",
                        p.getName(), p.getAge(), p.getUrgency(), p.getPatientId());
                Thread.sleep(200);
            }

            System.out.println("\n[SIMULATION SUMMARY] Intake completed:");
            System.out.println("  * Physicians Engaged in Treatment : " + service.getInTreatmentCount() + " / 3 Doctors");
            System.out.println("  * Emergency Queue Waiting        : " + service.getEmergencyWaitingCount());
            System.out.println("  * Priority Queue Waiting         : " + service.getPriorityWaitingCount());
            System.out.println("  * Normal Queue Waiting           : " + service.getNormalWaitingCount());

            List<Patient> waiting = service.getAllWaitingPatients();
            if (!waiting.isEmpty()) {
                Patient next = waiting.get(0);
                System.out.println("\n  [TRIAGE STATUS] Next Patient in Line for Consultation: #"
                        + next.getPatientId() + " " + next.getName() + " [" + next.getUrgency() + "]");
            }

            System.out.println("\n[NEXT STEP] Select Option [2] to inspect detailed waiting queues, or");
            System.out.println("            Select Option [8] to complete a treatment and assign the next patient.\n");

        } catch (Exception e) {
            System.out.println("[ERROR] Simulation execution error: " + e.getMessage());
        }
    }

    /**
     * Option 8: Complete Patient Treatment (Manual completion with confirmation)
     */
    private void handleManualCompletion() {
        System.out.println("\n--- [8] Complete Patient Treatment ---");

        List<Doctor> doctors = service.getDoctors();
        boolean anyBusy = false;

        System.out.println("Doctors Currently Treating Patients:");
        for (Doctor doc : doctors) {
            if (!doc.isAvailable() && doc.getCurrentPatient() != null) {
                anyBusy = true;
                Patient p = doc.getCurrentPatient();
                System.out.println("  Doctor ID [" + doc.getDoctorId() + "] : " + doc.getName()
                        + " -> Patient #" + p.getPatientId() + " " + p.getName() + " [" + p.getUrgency() + "]");
            }
        }

        if (!anyBusy) {
            System.out.println("\n[INFO] All doctors are currently available/idle. There are no active treatments to complete.\n");
            return;
        }

        System.out.print("\nEnter Doctor ID to complete treatment (1, 2, or 3, or 0 to cancel): ");
        String docInput = scanner.nextLine().trim();
        int docId;
        try {
            docId = Integer.parseInt(docInput);
        } catch (NumberFormatException e) {
            System.out.println("[ERROR] Invalid Doctor ID. Please enter 1, 2, or 3.\n");
            return;
        }

        if (docId == 0) {
            System.out.println("[INFO] Manual completion cancelled.\n");
            return;
        }

        Doctor selectedDoc = null;
        for (Doctor d : doctors) {
            if (d.getDoctorId() == docId) {
                selectedDoc = d;
                break;
            }
        }

        if (selectedDoc == null || selectedDoc.isAvailable() || selectedDoc.getCurrentPatient() == null) {
            System.out.println("\n[NOTICE] Doctor " + docId + " is not currently treating any patient.\n");
            return;
        }

        Patient patient = selectedDoc.getCurrentPatient();
        System.out.print("Confirm completion of treatment for Patient #" + patient.getPatientId()
                + " " + patient.getName() + " by " + selectedDoc.getName() + "? (Y/N): ");
        String confirm = scanner.nextLine().trim();

        if (!"Y".equalsIgnoreCase(confirm) && !"YES".equalsIgnoreCase(confirm)) {
            System.out.println("[INFO] Treatment completion cancelled by operator.\n");
            return;
        }

        String completedSummary = service.completeDoctorTreatmentManually(docId);
        if (completedSummary != null) {
            System.out.println("\n[OK] Treatment completed successfully for Patient " + completedSummary + "!");
            System.out.println("     " + selectedDoc.getName() + " is now AVAILABLE and automatically checks queues for next patient.\n");
        } else {
            System.out.println("\n[NOTICE] Doctor " + docId + " was already completed or has no active patient.\n");
        }
    }

    private static String truncate(String text, int maxLen) {
        if (text == null) return "";
        return text.length() > maxLen ? text.substring(0, maxLen - 2) + ".." : text;
    }
}
