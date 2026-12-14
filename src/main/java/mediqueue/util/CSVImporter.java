package mediqueue.util;

import mediqueue.exception.DuplicatePatientException;
import mediqueue.exception.InvalidPatientException;
import mediqueue.model.Patient;
import mediqueue.model.PatientStatus;
import mediqueue.model.Urgency;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * CSVImporter — Reads and validates patient records from CSV files.
 *
 * Supports:
 *   1. Full 10-column MediQueue export format:
 *      Patient ID,Name,Age,Symptoms,Urgency,Status,Assigned Doctor,Registered At,Treatment Started At,Treatment Completed At
 *   2. Compact 5-column format:
 *      Patient ID,Name,Age,Symptoms,Urgency
 *   3. Compact 4-column format (auto-generated ID):
 *      Name,Age,Symptoms,Urgency
 *
 * Demonstrates:
 *   - FileReader & BufferedReader with try-with-resources
 *   - HashSet<Integer> for O(1) duplicate Patient ID detection
 *   - RFC 4180 CSV quote/comma parsing
 *   - Custom exception validation (InvalidPatientException, DuplicatePatientException)
 */
public class CSVImporter {

    private static final DateTimeFormatter FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    /**
     * Parses and validates CSV rows from the specified file without mutating system state.
     *
     * @param file        source CSV file
     * @param existingIds set of patient IDs already present in the system
     * @return summary with valid Patient objects, duplicate count, and rejection reasons
     * @throws IOException if the file is missing, empty, or unreadable
     */
    public static CSVImportResult parsePatientsFromCSV(File file, Set<Integer> existingIds) throws IOException {
        if (file == null || !file.exists() || !file.isFile()) {
            throw new FileNotFoundException("CSV file not found: " + (file != null ? file.getPath() : "null"));
        }

        Set<Integer> seenIds = (existingIds != null) ? new HashSet<>(existingIds) : new HashSet<>();
        List<Patient> validPatients = new ArrayList<>();
        List<String> errorMessages = new ArrayList<>();

        int totalRows = 0;
        int duplicateCount = 0;
        int rejectedCount = 0;

        try (BufferedReader reader = new BufferedReader(new FileReader(file, StandardCharsets.UTF_8))) {
            String headerLine = reader.readLine();
            if (headerLine == null || headerLine.trim().isEmpty()) {
                throw new IOException("CSV file is empty or missing a header row.");
            }

            List<String> headerCols;
            try {
                headerCols = parseCSVLine(headerLine);
            } catch (InvalidPatientException e) {
                throw new IOException("Malformed CSV header: " + e.getMessage(), e);
            }
            boolean hasIdColumn = determineHasIdColumn(headerCols);

            String line;
            int lineNumber = 1;
            while ((line = reader.readLine()) != null) {
                lineNumber++;
                if (line.trim().isEmpty()) {
                    continue; // skip blank lines
                }
                totalRows++;

                try {
                    Patient patient = parseRow(line, hasIdColumn, seenIds);
                    if (patient.getPatientId() > 0) {
                        seenIds.add(patient.getPatientId());
                    }
                    validPatients.add(patient);
                } catch (DuplicatePatientException e) {
                    duplicateCount++;
                    errorMessages.add("Row " + lineNumber + " [Duplicate]: " + e.getMessage());
                } catch (InvalidPatientException e) {
                    rejectedCount++;
                    errorMessages.add("Row " + lineNumber + " [Invalid]: " + e.getMessage());
                }
            }
        }

        return new CSVImportResult(
                totalRows,
                validPatients.size(),
                rejectedCount,
                duplicateCount,
                validPatients,
                errorMessages
        );
    }

    private static boolean determineHasIdColumn(List<String> headerCols) throws IOException {
        if (headerCols.size() < 4) {
            throw new IOException("Malformed CSV header: expected at least 4 columns (Name,Age,Symptoms,Urgency).");
        }
        String first = headerCols.get(0).trim().toLowerCase();
        return first.contains("id");
    }

    private static Patient parseRow(String line, boolean hasIdColumn, Set<Integer> seenIds)
            throws InvalidPatientException, DuplicatePatientException {

        List<String> cols = parseCSVLine(line);
        int expectedMin = hasIdColumn ? 5 : 4;
        if (cols.size() < expectedMin) {
            throw new InvalidPatientException("Malformed CSV row (expected at least " + expectedMin
                    + " columns, found " + cols.size() + ").");
        }

        int offset = 0;
        int patientId = 0;
        if (hasIdColumn) {
            String idText = cols.get(0).trim();
            if (!idText.isEmpty()) {
                try {
                    patientId = Integer.parseInt(idText);
                } catch (NumberFormatException e) {
                    throw new InvalidPatientException("Invalid Patient ID '" + idText + "'.");
                }
                if (patientId <= 0) {
                    throw new InvalidPatientException("Patient ID must be positive: " + patientId);
                }
                if (seenIds.contains(patientId)) {
                    throw new DuplicatePatientException(patientId,
                            "Patient ID #" + patientId + " already exists.");
                }
            }
            offset = 1;
        }

        String name = cols.get(offset).trim();
        String ageText = cols.get(offset + 1).trim();
        String symptoms = cols.get(offset + 2).trim();
        String urgencyText = cols.get(offset + 3).trim();

        validateBasicFields(name, ageText, symptoms, urgencyText);
        int age = Integer.parseInt(ageText);
        Urgency urgency = parseUrgency(urgencyText);

        PatientStatus status = PatientStatus.WAITING;
        String assignedDoctor = null;
        LocalDateTime registeredAt = LocalDateTime.now();
        LocalDateTime startedAt = null;
        LocalDateTime completedAt = null;

        if (cols.size() > offset + 4 && !cols.get(offset + 4).trim().isEmpty()) {
            status = parseStatus(cols.get(offset + 4).trim());
        }
        // Only preserve COMPLETED historical status; active IN_TREATMENT rows become WAITING on import
        if (status == PatientStatus.IN_TREATMENT) {
            status = PatientStatus.WAITING;
        }
        if (status == PatientStatus.COMPLETED && cols.size() > offset + 5) {
            String doc = cols.get(offset + 5).trim();
            if (!doc.isEmpty() && !"N/A".equalsIgnoreCase(doc) && !"—".equals(doc)) {
                assignedDoctor = doc;
            }
        }
        if (cols.size() > offset + 6 && !cols.get(offset + 6).trim().isEmpty()) {
            LocalDateTime parsedReg = parseDateTimeSafe(cols.get(offset + 6).trim());
            if (parsedReg != null) {
                registeredAt = parsedReg;
            }
        }
        if (status == PatientStatus.COMPLETED) {
            if (cols.size() > offset + 7 && !cols.get(offset + 7).trim().isEmpty()) {
                startedAt = parseDateTimeSafe(cols.get(offset + 7).trim());
            }
            if (cols.size() > offset + 8 && !cols.get(offset + 8).trim().isEmpty()) {
                completedAt = parseDateTimeSafe(cols.get(offset + 8).trim());
            }
        }

        return new Patient(patientId, name, age, symptoms, urgency, status,
                assignedDoctor, registeredAt, startedAt, completedAt);
    }

    private static void validateBasicFields(String name, String ageText, String symptoms, String urgencyText)
            throws InvalidPatientException {
        if (name.isEmpty() || !name.matches(".*[a-zA-Z].*")) {
            throw new InvalidPatientException("Invalid patient name '" + name + "'.");
        }
        if (name.length() > 100) {
            throw new InvalidPatientException("Patient name exceeds 100 characters.");
        }
        int age;
        try {
            age = Integer.parseInt(ageText);
        } catch (NumberFormatException e) {
            throw new InvalidPatientException("Invalid age '" + ageText + "'.");
        }
        if (age <= 0 || age > 150) {
            throw new InvalidPatientException("Age out of range (1-150): " + age);
        }
        if (symptoms.isEmpty()) {
            throw new InvalidPatientException("Symptoms cannot be empty.");
        }
        if (urgencyText.isEmpty()) {
            throw new InvalidPatientException("Urgency category cannot be empty.");
        }
    }

    private static Urgency parseUrgency(String text) throws InvalidPatientException {
        try {
            return Urgency.fromString(text);
        } catch (IllegalArgumentException e) {
            throw new InvalidPatientException("Unknown urgency '" + text + "' (expected EMERGENCY, PRIORITY, or NORMAL).");
        }
    }

    private static PatientStatus parseStatus(String text) throws InvalidPatientException {
        String normalized = text.trim().toUpperCase().replace(" ", "_");
        try {
            return PatientStatus.valueOf(normalized);
        } catch (IllegalArgumentException e) {
            throw new InvalidPatientException("Unknown status '" + text + "'.");
        }
    }

    private static LocalDateTime parseDateTimeSafe(String text) {
        try {
            return LocalDateTime.parse(text, FORMATTER);
        } catch (DateTimeParseException e) {
            return null;
        }
    }

    /**
     * Parses a single RFC 4180 CSV line supporting quoted fields and escaped quotes ("").
     */
    public static List<String> parseCSVLine(String line) throws InvalidPatientException {
        List<String> fields = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean inQuotes = false;

        for (int i = 0; i < line.length(); i++) {
            char ch = line.charAt(i);
            if (inQuotes) {
                if (ch == '"') {
                    if (i + 1 < line.length() && line.charAt(i + 1) == '"') {
                        current.append('"');
                        i++; // skip escaped quote
                    } else {
                        inQuotes = false;
                    }
                } else {
                    current.append(ch);
                }
            } else {
                if (ch == '"') {
                    if (current.length() == 0) {
                        inQuotes = true;
                    } else {
                        throw new InvalidPatientException("Unexpected quote character in CSV field.");
                    }
                } else if (ch == ',') {
                    fields.add(current.toString());
                    current.setLength(0);
                } else {
                    current.append(ch);
                }
            }
        }

        if (inQuotes) {
            throw new InvalidPatientException("Unclosed quote in CSV row.");
        }

        fields.add(current.toString());
        return fields;
    }
}
