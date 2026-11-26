package mediqueue.util;

import mediqueue.model.Patient;

import java.io.BufferedWriter;
import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * CSVExporter — Utility class for exporting patient records to CSV format.
 *
 * Demonstrates:
 *   - File handling with FileWriter & BufferedWriter
 *   - Try-with-resources for automatic file stream closure
 *   - Proper CSV escaping (quotes, commas, line breaks)
 *   - Stream API & Lambdas for formatting
 */
public class CSVExporter {

    private static final DateTimeFormatter FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    /**
     * Exports the given list of patients to a CSV file.
     *
     * @param patients list of patients to export
     * @param file target destination file
     * @return number of records exported
     * @throws IOException on I/O failure
     */
    public static int exportToCSV(List<Patient> patients, File file) throws IOException {
        if (patients == null || file == null) {
            throw new IllegalArgumentException("Patients list and target file must not be null.");
        }

        // Try-with-resources guarantees file handle is closed cleanly
        try (BufferedWriter writer = new BufferedWriter(new FileWriter(file, StandardCharsets.UTF_8))) {
            // Write CSV Header
            writer.write("Patient ID,Name,Age,Symptoms,Urgency,Status,Assigned Doctor,Registered At,Treatment Started At,Treatment Completed At");
            writer.newLine();

            // Write each patient record
            for (Patient p : patients) {
                StringBuilder sb = new StringBuilder();
                sb.append(p.getPatientId()).append(",");
                sb.append(escapeCSV(p.getName())).append(",");
                sb.append(p.getAge()).append(",");
                sb.append(escapeCSV(p.getSymptoms())).append(",");
                sb.append(p.getUrgency() != null ? p.getUrgency().name() : "").append(",");
                sb.append(p.getStatus() != null ? p.getStatus().getDisplayName() : "").append(",");
                sb.append(escapeCSV(p.getAssignedDoctor() != null ? p.getAssignedDoctor() : "N/A")).append(",");
                sb.append(p.getRegisteredAt() != null ? FORMATTER.format(p.getRegisteredAt()) : "").append(",");
                sb.append(p.getTreatmentStartedAt() != null ? FORMATTER.format(p.getTreatmentStartedAt()) : "").append(",");
                sb.append(p.getTreatmentCompletedAt() != null ? FORMATTER.format(p.getTreatmentCompletedAt()) : "");

                writer.write(sb.toString());
                writer.newLine();
            }

            writer.flush();
            return patients.size();
        }
    }

    /**
     * Escapes standard CSV special characters (commas, quotes, newlines).
     * Follows RFC 4180 standard.
     */
    private static String escapeCSV(String value) {
        if (value == null) {
            return "";
        }
        boolean containsSpecial = value.contains(",") || value.contains("\"") || value.contains("\n") || value.contains("\r");
        if (containsSpecial) {
            return "\"" + value.replace("\"", "\"\"") + "\"";
        }
        return value;
    }
}
