package mediqueue.util;

import mediqueue.model.Patient;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * CSVImportResult — Holds the outcome of a CSV import batch, including
 * valid parsed patients, counts of rejected/duplicate rows, and error details.
 */
public class CSVImportResult {

    private final int totalRows;
    private final int successCount;
    private final int rejectedCount;
    private final int duplicateCount;
    private final List<Patient> importedPatients;
    private final List<String> errorMessages;

    public CSVImportResult(int totalRows,
                           int successCount,
                           int rejectedCount,
                           int duplicateCount,
                           List<Patient> importedPatients,
                           List<String> errorMessages) {
        this.totalRows = totalRows;
        this.successCount = successCount;
        this.rejectedCount = rejectedCount;
        this.duplicateCount = duplicateCount;
        this.importedPatients = importedPatients != null
                ? Collections.unmodifiableList(new ArrayList<>(importedPatients))
                : Collections.emptyList();
        this.errorMessages = errorMessages != null
                ? Collections.unmodifiableList(new ArrayList<>(errorMessages))
                : Collections.emptyList();
    }

    public int getTotalRows() { return totalRows; }
    public int getSuccessCount() { return successCount; }
    public int getRejectedCount() { return rejectedCount; }
    public int getDuplicateCount() { return duplicateCount; }
    public List<Patient> getImportedPatients() { return importedPatients; }
    public List<String> getErrorMessages() { return errorMessages; }

    public String formatSummary() {
        StringBuilder sb = new StringBuilder();
        sb.append("CSV Import Summary:\n");
        sb.append("  Total Data Rows : ").append(totalRows).append("\n");
        sb.append("  Imported (OK)   : ").append(successCount).append("\n");
        sb.append("  Duplicates      : ").append(duplicateCount).append("\n");
        sb.append("  Rejected        : ").append(rejectedCount);

        if (!errorMessages.isEmpty()) {
            sb.append("\n\nDetails (up to 10 issues):\n");
            int limit = Math.min(10, errorMessages.size());
            for (int i = 0; i < limit; i++) {
                sb.append("  - ").append(errorMessages.get(i)).append("\n");
            }
            if (errorMessages.size() > limit) {
                sb.append("  ... and ").append(errorMessages.size() - limit).append(" more.");
            }
        }
        return sb.toString();
    }
}
