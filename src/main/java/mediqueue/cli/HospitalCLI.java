package mediqueue.cli;

import mediqueue.exception.DuplicatePatientException;
import mediqueue.exception.InvalidPatientException;
import mediqueue.exception.PatientOperationException;
import mediqueue.model.Doctor;
import mediqueue.model.Patient;
import mediqueue.model.PatientReport;
import mediqueue.model.PatientStatus;
import mediqueue.model.Urgency;
import mediqueue.service.AnalyticsService;
import mediqueue.service.HospitalService;
import mediqueue.util.CSVExporter;
import mediqueue.util.CSVImportResult;

import java.io.File;
import java.io.IOException;
import java.sql.SQLException;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Scanner;

/**
 * HospitalCLI — Professional Terminal Interface for MediQueue.
 *
 * Highlights:
 *   - Direct startup into main menu without mode selection prompts
 *   - Clean ASCII formatting compatible with Windows PowerShell and CMD
 *   - Complete CRUD (Register, View, Search/Filter, Edit, Delete with in-treatment guard)
 *   - Stream API Analytics Report & CSV Import / Export
 *   - Manual Treatment Completion (Option 12) with confirmation prompt
 */
public class HospitalCLI {

    private final HospitalService service;
    private final boolean dbConnected;
    private final Scanner scanner;

    public HospitalCLI(HospitalService service, boolean dbConnected) {
        this.service = service;
        this.dbConnected = dbConnected;
        this.scanner = new Scanner(System.in);
    }

    public void start() {
        printBanner();
        service.start();

        System.out.println("[INIT] Connected to MySQL: " + (dbConnected ? "YES (mediqueue_db)" : "NO (In-Memory Fallback)"));
        System.out.println("[INIT] 3 Doctor threads initialized (Dr. Sharma, Dr. Verma, Dr. Patel).");
        System.out.println("[INIT] Manual treatment workflow active. Ready for patient management.\n");

        boolean running = true;
        while (running) {
            printMenu();
            System.out.print("Enter your choice (1-13): ");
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
                    handleSearchAndFilter();
                    break;
                case "6":
                    handleEditPatient();
                    break;
                case "7":
                    handleDeletePatient();
                    break;
                case "8":
                    handleAnalyticsReport();
                    break;
                case "9":
                    handleImportCSV();
                    break;
                case "10":
                    handleExportCSV();
                    break;
                case "11":
                    handleQueueSimulation();
                    break;
                case "12":
                    handleManualCompletion();
                    break;
                case "13":
                    running = false;
                    System.out.println("\n[SYSTEM] Shutting down doctor threads gracefully...");
                    service.shutdown();
                    System.out.println("[SYSTEM] MediQueue terminated successfully.\n");
                    System.exit(0);
                    break;
                default:
                    System.out.println("\n[ERROR] Invalid choice. Please enter a number between 1 and 13.");
            }

            try {
                Thread.sleep(250);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            }
        }
    }

    private void printBanner() {
        System.out.println();
        System.out.println("========================================================================");
        System.out.println("       MediQueue -- Smart Hospital Emergency & Multi-Queue System       ");
        System.out.println("                  Prioritize Care. Optimize Queues.                     ");
        System.out.println("========================================================================");
        System.out.println("Database Status : " + (dbConnected ? "CONNECTED (MySQL mediqueue_db)" : "OFFLINE (In-Memory Fallback Mode)"));
        System.out.println("Active Doctors  : Dr. Sharma (Doc 1), Dr. Verma (Doc 2), Dr. Patel (Doc 3)");
        System.out.println("Workflow Mode   : Operator-Driven Manual Patient Treatment");
        System.out.println("========================================================================");
    }

    private void printMenu() {
        System.out.println("\n======================== MAIN MENU ========================");
        System.out.println("  [1]  Register New Patient");
        System.out.println("  [2]  View Waiting Queues and Summary");
        System.out.println("  [3]  View Live Doctor Status");
        System.out.println("  [4]  View All Patient Records and Treatment History");
        System.out.println("  [5]  Search & Filter Patients");
        System.out.println("  [6]  Edit Patient Record");
        System.out.println("  [7]  Delete Patient Record");
        System.out.println("  [8]  View Analytics & Stream Report");
        System.out.println("  [9]  Import Patient Records from CSV");
        System.out.println("  [10] Export Patient Records to CSV");
        System.out.println("  [11] Run Queue Simulation");
        System.out.println("  [12] Complete Patient Treatment");
        System.out.println("  [13] Exit Application");
        System.out.println("===========================================================");
    }

    private void handleRegisterPatient() {
        System.out.println("\n--- [1] Register New Patient ---");
        try {
            System.out.print("Enter Patient ID (press Enter for auto-ID): ");
            String idText = scanner.nextLine().trim();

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
            else if ("3".equals(uChoice)) urgency = Urgency.NORMAL;
            else throw new InvalidPatientException("Invalid urgency choice '" + uChoice + "'. Select 1, 2, or 3.");

            Patient p = service.registerPatientWithOptionalId(idText, name, age, symptoms, urgency);
            System.out.println("\n[OK] Patient Registered Successfully!");
            System.out.println("     Patient ID : #" + p.getPatientId());
            System.out.println("     Name       : " + p.getName());
            System.out.println("     Urgency    : " + p.getUrgency());
            System.out.println("     Status     : " + p.getStatus().getDisplayName());
            System.out.println("     Queue      : Enqueued into " + p.getUrgency() + " Queue.\n");

        } catch (InvalidPatientException | DuplicatePatientException e) {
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
            int busyDocs = service.getInTreatmentCount();
            if (busyDocs > 0) {
                System.out.println("[NOTE] 0 patients waiting in queue. Active doctors:");
                for (Doctor d : service.getDoctors()) {
                    if (!d.isAvailable() && d.getCurrentPatient() != null) {
                        Patient cp = d.getCurrentPatient();
                        System.out.println("  * " + d.getName() + " -> Patient #" + cp.getPatientId()
                                + " " + cp.getName() + " [" + cp.getUrgency() + "]");
                    } else {
                        System.out.println("  * " + d.getName() + " -> AVAILABLE (Idle)");
                    }
                }
                System.out.println();
            } else {
                System.out.println("[NOTE] The waiting queue is currently empty and all 3 doctors are AVAILABLE.\n");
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

    private void handleSearchAndFilter() {
        System.out.println("\n--- [5] Search & Filter Patient Records ---");
        System.out.print("Enter Name, ID, or Symptoms (blank for all): ");
        String q = scanner.nextLine().trim();

        System.out.print("Filter Urgency [ALL / EMERGENCY / PRIORITY / NORMAL]: ");
        String urgInput = scanner.nextLine().trim().toUpperCase();
        Urgency urgFilter = null;
        if (!urgInput.isEmpty() && !"ALL".equals(urgInput)) {
            try {
                urgFilter = Urgency.fromString(urgInput);
            } catch (IllegalArgumentException e) {
                System.out.println("[WARN] Unknown urgency filter, showing all urgencies.");
            }
        }

        System.out.print("Filter Status [ALL / WAITING / IN_TREATMENT / COMPLETED]: ");
        String stInput = scanner.nextLine().trim().toUpperCase();
        PatientStatus statusFilter = null;
        if (!stInput.isEmpty() && !"ALL".equals(stInput)) {
            try {
                statusFilter = PatientStatus.valueOf(stInput);
            } catch (IllegalArgumentException e) {
                System.out.println("[WARN] Unknown status filter, showing all statuses.");
            }
        }

        List<Patient> results = service.searchAndFilterPatients(
                q, urgFilter, statusFilter, AnalyticsService.SortOption.PRIORITY_FIFO);
        System.out.println("\nFiltered Results (" + results.size() + " matches):");
        renderPatientTable(results);
    }

    private void handleEditPatient() {
        System.out.println("\n--- [6] Edit Patient Record ---");
        System.out.print("Enter Patient ID to edit: ");
        int id;
        try {
            id = Integer.parseInt(scanner.nextLine().trim());
        } catch (NumberFormatException e) {
            System.out.println("[ERROR] Invalid numeric Patient ID.\n");
            return;
        }

        Patient existing = service.getPatientById(id);
        if (existing == null) {
            System.out.println("[NOTICE] Patient #" + id + " was not found.\n");
            return;
        }
        if (existing.getStatus() == PatientStatus.IN_TREATMENT) {
            System.out.println("[BLOCKED] Patient #" + id + " is currently undergoing treatment and cannot be edited.\n");
            return;
        }

        System.out.println("Editing Patient #" + id + " (press Enter to keep current value):");
        System.out.print("Name [" + existing.getName() + "]: ");
        String newName = scanner.nextLine().trim();
        if (newName.isEmpty()) newName = existing.getName();

        System.out.print("Age [" + existing.getAge() + "]: ");
        String newAge = scanner.nextLine().trim();
        if (newAge.isEmpty()) newAge = String.valueOf(existing.getAge());

        System.out.print("Symptoms [" + existing.getSymptoms() + "]: ");
        String newSymptoms = scanner.nextLine().trim();
        if (newSymptoms.isEmpty()) newSymptoms = existing.getSymptoms();

        System.out.print("Urgency [" + existing.getUrgency() + "] (EMERGENCY/PRIORITY/NORMAL): ");
        String urgStr = scanner.nextLine().trim();
        Urgency newUrgency = existing.getUrgency();
        if (!urgStr.isEmpty()) {
            try {
                newUrgency = Urgency.fromString(urgStr);
            } catch (IllegalArgumentException e) {
                System.out.println("[ERROR] Invalid urgency category.\n");
                return;
            }
        }

        try {
            Patient updated = service.editPatient(id, newName, newAge, newSymptoms, newUrgency);
            System.out.println("[OK] Patient #" + updated.getPatientId() + " updated successfully.\n");
        } catch (InvalidPatientException | PatientOperationException e) {
            System.out.println("[ERROR] " + e.getMessage() + "\n");
        } catch (SQLException e) {
            System.out.println("[DATABASE ERROR] " + e.getMessage() + "\n");
        }
    }

    private void handleDeletePatient() {
        System.out.println("\n--- [7] Delete Patient Record ---");
        System.out.print("Enter Patient ID to delete: ");
        int id;
        try {
            id = Integer.parseInt(scanner.nextLine().trim());
        } catch (NumberFormatException e) {
            System.out.println("[ERROR] Invalid numeric Patient ID.\n");
            return;
        }

        Patient existing = service.getPatientById(id);
        if (existing == null) {
            System.out.println("[NOTICE] Patient #" + id + " was not found.\n");
            return;
        }
        if (existing.getStatus() == PatientStatus.IN_TREATMENT) {
            System.out.println("[BLOCKED] Cannot delete Patient #" + id + " while undergoing treatment.\n");
            return;
        }

        System.out.print("Confirm deletion of Patient #" + id + " (" + existing.getName() + ")? (Y/N): ");
        String confirm = scanner.nextLine().trim();
        if (!"Y".equalsIgnoreCase(confirm) && !"YES".equalsIgnoreCase(confirm)) {
            System.out.println("[INFO] Deletion cancelled.\n");
            return;
        }

        try {
            service.deletePatient(id);
            System.out.println("[OK] Patient #" + id + " deleted successfully.\n");
        } catch (PatientOperationException e) {
            System.out.println("[ERROR] " + e.getMessage() + "\n");
        } catch (SQLException e) {
            System.out.println("[DATABASE ERROR] " + e.getMessage() + "\n");
        }
    }

    private void handleAnalyticsReport() {
        System.out.println("\n--- [8] Stream API Analytics & Report ---");
        PatientReport report = service.generateAnalyticsReport();
        System.out.println(report.formatTextReport());
        System.out.println();
    }

    private void handleImportCSV() {
        System.out.println("\n--- [9] Import Patient Records from CSV ---");
        System.out.print("Enter CSV file path (e.g., exports/sample.csv): ");
        String path = scanner.nextLine().trim();
        if (path.isEmpty()) {
            System.out.println("[INFO] Import cancelled.\n");
            return;
        }
        try {
            CSVImportResult result = service.importPatientsFromCSV(new File(path));
            System.out.println("\n" + result.formatSummary() + "\n");
        } catch (IOException e) {
            System.out.println("[ERROR] CSV import failed: " + e.getMessage() + "\n");
        }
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
        System.out.println("\n--- [10] Export Patient Records to CSV ---");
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

    private void handleQueueSimulation() {
        System.out.println("\n========================================================================");
        System.out.println("             QUEUE MANAGEMENT SIMULATION: Patient Influx Load           ");
        System.out.println("========================================================================");

        try {
            System.out.println("\n[SIMULATION START] Processing multi-urgency patient admissions...");

            String[][] surgePatients = {
                {"Rajesh Kumar", "52", "Acute Chest Tightness", "EMERGENCY"},
                {"Sunita Sharma", "41", "Severe Abdominal Pain", "PRIORITY"},
                {"Amit Patel", "29", "Seasonal Viral Symptoms", "NORMAL"},
                {"Priya Verma", "34", "Sudden Dyspnea / Asthma", "EMERGENCY"},
                {"Vikas Malhotra", "63", "Deep Hand Laceration", "PRIORITY"},
                {"Ananya Iyer", "22", "Sprained Ankle / Swelling", "NORMAL"}
            };

            for (String[] entry : surgePatients) {
                Patient p = service.registerPatient(entry[0], entry[1], entry[2], Urgency.valueOf(entry[3]));
                System.out.printf("  * Registered: %-16s [Age: %2d] [%-9s] -> ID #%-3d\n",
                        p.getName(), p.getAge(), p.getUrgency(), p.getPatientId());
                Thread.sleep(150);
            }

            System.out.println("\n[SIMULATION SUMMARY] Intake completed:");
            System.out.println("  * Physicians Engaged in Treatment : " + service.getInTreatmentCount() + " / 3 Doctors");
            System.out.println("  * Emergency Queue Waiting        : " + service.getEmergencyWaitingCount());
            System.out.println("  * Priority Queue Waiting         : " + service.getPriorityWaitingCount());
            System.out.println("  * Normal Queue Waiting           : " + service.getNormalWaitingCount());
            System.out.println();

        } catch (Exception e) {
            System.out.println("[ERROR] Simulation execution error: " + e.getMessage());
        }
    }

    private void handleManualCompletion() {
        System.out.println("\n--- [12] Complete Patient Treatment ---");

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
            System.out.println("\n[INFO] All doctors are currently available/idle.\n");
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
            System.out.println("\n[OK] Treatment completed successfully for Patient " + completedSummary + "!\n");
        } else {
            System.out.println("\n[NOTICE] Doctor " + docId + " was already completed or has no active patient.\n");
        }
    }

    private static String truncate(String text, int maxLen) {
        if (text == null) return "";
        return text.length() > maxLen ? text.substring(0, maxLen - 2) + ".." : text;
    }
}
