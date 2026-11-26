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
 * HospitalCLI — Fully interactive Terminal / Console Interface for MediQueue V1.0.
 *
 * Provides a clean terminal-based interface with:
 *   - Interactive menu (Register, View Queues, Doctor Status, Search, Export, Auto-Demo)
 *   - Live multithreading event logging
 *   - Formatted ASCII tables
 *   - Zero GUI dependencies (works entirely in Command Prompt / PowerShell)
 */
public class HospitalCLI implements HospitalService.ServiceUpdateListener {

    private final HospitalService service;
    private final boolean dbConnected;
    private final Scanner scanner;
    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("HH:mm:ss");

    public HospitalCLI(HospitalService service, boolean dbConnected) {
        this.service = service;
        this.dbConnected = dbConnected;
        this.scanner = new Scanner(System.in);
        service.addUpdateListener(this);
    }

    public void start() {
        // Start background doctor threads
        service.start();

        printBanner();

        boolean running = true;
        while (running) {
            printMenu();
            System.out.print("👉 Enter your choice (1-8): ");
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
                    handleAutoDemo();
                    break;
                case "8":
                    running = false;
                    System.out.println("\n[SYSTEM] Shutting down doctor threads and exiting...");
                    service.shutdown();
                    System.out.println("[SYSTEM] Goodbye!\n");
                    System.exit(0);
                    break;
                default:
                    System.out.println("❌ Invalid choice. Please enter a number from 1 to 8.\n");
            }

            // Brief pause before redisplaying menu
            try {
                Thread.sleep(500);
            } catch (InterruptedException ignored) {}
        }
    }

    private void printBanner() {
        System.out.println();
        System.out.println("========================================================================");
        System.out.println("     MediQueue V1.0 — Hospital Emergency & Queue Management System      ");
        System.out.println("                Prioritize Care. Optimize Queues.                       ");
        System.out.println("========================================================================");
        System.out.println("Database Status: " + (dbConnected ? "CONNECTED (MySQL mediqueue_db)" : "OFFLINE (In-Memory Queue Mode)"));
        System.out.println("Doctor Threads : 3 Active Threads (Dr. Sharma, Dr. Verma, Dr. Patel)");
        System.out.println("========================================================================\n");
    }

    private void printMenu() {
        System.out.println("\n======================== MAIN MENU ========================");
        System.out.println("  [1] Register New Patient (Emergency / Priority / Normal)");
        System.out.println("  [2] View Current Waiting Queues & Summary");
        System.out.println("  [3] View Live Doctor Status (3 Threads)");
        System.out.println("  [4] View All Patient Records & Treatment History");
        System.out.println("  [5] Search Patients by Name or ID");
        System.out.println("  [6] Export Patient Records to CSV File");
        System.out.println("  [7] Run Automated Multithreading & Priority Demo (For Viva!)");
        System.out.println("  [8] Exit MediQueue");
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
            System.out.println("\n✅ SUCCESS: Patient Registered!");
            System.out.println("   ID       : #" + p.getPatientId());
            System.out.println("   Name     : " + p.getName());
            System.out.println("   Urgency  : " + p.getUrgency());
            System.out.println("   Status   : " + p.getStatus().getDisplayName());
            System.out.println("   Queue    : Added to " + p.getUrgency() + " Queue");
            System.out.println("   Notice   : Waiting doctor threads notified via notifyAll()!\n");

        } catch (InvalidPatientException e) {
            System.out.println("\n❌ VALIDATION ERROR: " + e.getMessage());
        } catch (SQLException e) {
            System.out.println("\n❌ DATABASE ERROR: " + e.getMessage());
        }
    }

    private void displayQueueStatus() {
        System.out.println("\n--- [2] Live Waiting Queue Summary ---");
        System.out.println("+----------------------+---------------+");
        System.out.println("| Queue Category       | Waiting Count |");
        System.out.println("+----------------------+---------------+");
        System.out.printf("| 🚨 EMERGENCY Queue   | %-13d |\n", service.getEmergencyWaitingCount());
        System.out.printf("| ⚠️  PRIORITY Queue    | %-13d |\n", service.getPriorityWaitingCount());
        System.out.printf("| 🟢 NORMAL Queue      | %-13d |\n", service.getNormalWaitingCount());
        System.out.printf("| ✅ Total Completed   | %-13d |\n", service.getCompletedCount());
        System.out.println("+----------------------+---------------+");
        System.out.println("Priority Rule: EMERGENCY > PRIORITY > NORMAL (Within same urgency: FIFO)\n");
    }

    private void displayDoctorStatus() {
        System.out.println("\n--- [3] Live Doctor Thread Status ---");
        List<Doctor> doctors = service.getDoctors();
        System.out.println("+-------------------------+----------------------+------------------------------------+");
        System.out.println("| Doctor Name             | Status               | Current Assignment                 |");
        System.out.println("+-------------------------+----------------------+------------------------------------+");
        for (Doctor doc : doctors) {
            String status = doc.isAvailable() ? "AVAILABLE (Waiting)" : "TREATING PATIENT";
            String assignment = "Idle (Waiting in queue.wait())";
            if (doc.getCurrentPatient() != null) {
                Patient p = doc.getCurrentPatient();
                assignment = "#" + p.getPatientId() + " " + p.getName() + " (" + p.getUrgency() + ")";
            }
            System.out.printf("| %-23s | %-20s | %-34s |\n", doc.getName(), status, assignment);
        }
        System.out.println("+-------------------------+----------------------+------------------------------------+\n");
    }

    private void displayAllPatients() {
        System.out.println("\n--- [4] Patient Records & Treatment History ---");
        List<Patient> patients = service.getAllPatients();
        renderPatientTable(patients);
    }

    private void handleSearch() {
        System.out.println("\n--- [5] Search Patients ---");
        System.out.print("Enter Patient Name or ID to search: ");
        String q = scanner.nextLine().trim();
        List<Patient> results = service.searchPatients(q);
        System.out.println("\nFound " + results.size() + " matching record(s):");
        renderPatientTable(results);
    }

    private void renderPatientTable(List<Patient> list) {
        if (list == null || list.isEmpty()) {
            System.out.println("No patient records found.\n");
            return;
        }

        System.out.println("+-----+----------------------+-----+-----------+---------------+-------------------------+");
        System.out.println("| ID  | Patient Name         | Age | Urgency   | Status        | Assigned Doctor         |");
        System.out.println("+-----+----------------------+-----+-----------+---------------+-------------------------+");
        for (Patient p : list) {
            String doc = p.getAssignedDoctor() != null ? p.getAssignedDoctor() : "—";
            System.out.printf("| %-3d | %-20s | %-3d | %-9s | %-13s | %-23s |\n",
                    p.getPatientId(),
                    truncate(p.getName(), 20),
                    p.getAge(),
                    p.getUrgency(),
                    p.getStatus().getDisplayName(),
                    truncate(doc, 23));
        }
        System.out.println("+-----+----------------------+-----+-----------+---------------+-------------------------+\n");
    }

    private void handleExportCSV() {
        System.out.println("\n--- [6] Export Patient Records to CSV ---");
        File dir = new File("exports");
        if (!dir.exists()) dir.mkdirs();

        File file = new File(dir, "mediqueue_patients_" + System.currentTimeMillis() + ".csv");
        try {
            List<Patient> list = service.getAllPatients();
            int count = CSVExporter.exportToCSV(list, file);
            System.out.println("✅ Successfully exported " + count + " records to:");
            System.out.println("   " + file.getAbsolutePath() + "\n");
        } catch (Exception e) {
            System.out.println("❌ Export failed: " + e.getMessage() + "\n");
        }
    }

    /**
     * Automated Live Demonstration for the Viva/Evaluation:
     * Registers 5 patients with mixed urgencies to immediately show:
     *   1. 3 doctors picking up patients concurrently
     *   2. Emergency patients jumping ahead of Normal/Priority patients
     */
    private void handleAutoDemo() {
        System.out.println("\n--- [7] Running Automated Live Multithreading Demo ---");
        System.out.println("Registering 5 test patients in quick succession to demonstrate:");
        System.out.println("  1. Concurrent doctor processing (all 3 doctors busy)");
        System.out.println("  2. Priority queue ordering (EMERGENCY jumps ahead of NORMAL)");
        System.out.println("---------------------------------------------------------");

        try {
            service.registerPatient("Aarav Mehta", "32", "Routine Health Checkup", Urgency.NORMAL);
            Thread.sleep(400);
            service.registerPatient("Priya Singh", "28", "High Fever and Migraine", Urgency.PRIORITY);
            Thread.sleep(400);
            service.registerPatient("Rajesh Kumar", "58", "Severe Chest Pain & Cardiac Event", Urgency.EMERGENCY);
            Thread.sleep(400);
            service.registerPatient("Sunita Sharma", "44", "Mild Cough & Cold", Urgency.NORMAL);
            Thread.sleep(400);
            service.registerPatient("Vikram Malhotra", "65", "Acute Trauma / Bleeding", Urgency.EMERGENCY);

            System.out.println("\n✅ 5 test patients registered! Watch the live logs below as the 3 doctors treat them...\n");
        } catch (Exception e) {
            System.out.println("Demo registration error: " + e.getMessage());
        }
    }

    private static String truncate(String text, int maxLen) {
        if (text == null) return "";
        return text.length() > maxLen ? text.substring(0, maxLen - 2) + ".." : text;
    }

    // --- Service Event Callbacks (Live Console Stream) ---

    @Override
    public void onDataChanged() {}

    @Override
    public void onDoctorUpdated(Doctor doctor) {}

    @Override
    public void onLogMessage(String message) {
        System.out.println("  " + message);
    }
}
