package mediqueue.model;

import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * PatientReport — Snapshot analytics summary produced by AnalyticsService.
 *
 * Demonstrates:
 *   - Encapsulation (immutable report fields)
 *   - Wrapper types (Long, Double)
 *   - Multidimensional array (3x3 matrix: Urgency x Status)
 *   - StringBuilder for formatted report generation
 */
public class PatientReport {

    private final long totalPatients;
    private final long emergencyCount;
    private final long priorityCount;
    private final long generalCount;
    private final long waitingCount;
    private final long inTreatmentCount;
    private final long completedCount;
    private final double averageAge;
    private final List<String> activeDoctors;
    private final Map<Urgency, Long> categoryCounts;
    private final int[][] categoryStatusMatrix; // [urgencyIndex][statusIndex]

    public PatientReport(long totalPatients,
                         long emergencyCount,
                         long priorityCount,
                         long generalCount,
                         long waitingCount,
                         long inTreatmentCount,
                         long completedCount,
                         double averageAge,
                         List<String> activeDoctors,
                         Map<Urgency, Long> categoryCounts,
                         int[][] categoryStatusMatrix) {
        this.totalPatients = totalPatients;
        this.emergencyCount = emergencyCount;
        this.priorityCount = priorityCount;
        this.generalCount = generalCount;
        this.waitingCount = waitingCount;
        this.inTreatmentCount = inTreatmentCount;
        this.completedCount = completedCount;
        this.averageAge = averageAge;
        this.activeDoctors = activeDoctors != null ? Collections.unmodifiableList(activeDoctors) : Collections.emptyList();
        this.categoryCounts = categoryCounts != null ? Collections.unmodifiableMap(categoryCounts) : Collections.emptyMap();
        this.categoryStatusMatrix = copyMatrix(categoryStatusMatrix);
    }

    private static int[][] copyMatrix(int[][] source) {
        int[][] copy = new int[3][3];
        if (source != null) {
            for (int r = 0; r < Math.min(3, source.length); r++) {
                System.arraycopy(source[r], 0, copy[r], 0, Math.min(3, source[r].length));
            }
        }
        return copy;
    }

    public long getTotalPatients() { return totalPatients; }
    public long getEmergencyCount() { return emergencyCount; }
    public long getPriorityCount() { return priorityCount; }
    public long getGeneralCount() { return generalCount; }
    public long getWaitingCount() { return waitingCount; }
    public long getInTreatmentCount() { return inTreatmentCount; }
    public long getCompletedCount() { return completedCount; }
    public double getAverageAge() { return averageAge; }
    public List<String> getActiveDoctors() { return activeDoctors; }
    public Map<Urgency, Long> getCategoryCounts() { return categoryCounts; }

    public int[][] getCategoryStatusMatrix() {
        return copyMatrix(categoryStatusMatrix);
    }

    /**
     * Formats the full analytics report using StringBuilder.
     */
    public String formatTextReport() {
        StringBuilder sb = new StringBuilder();
        sb.append("================ MEDIQUEUE ANALYTICS REPORT ================\n");
        sb.append(String.format("Total Registered Patients : %d%n", totalPatients));
        sb.append(String.format("Average Patient Age       : %.1f years%n", averageAge));
        sb.append("------------------------------------------------------------\n");
        sb.append("By Urgency Category:\n");
        sb.append(String.format("  * EMERGENCY             : %d%n", emergencyCount));
        sb.append(String.format("  * PRIORITY              : %d%n", priorityCount));
        sb.append(String.format("  * GENERAL (NORMAL)      : %d%n", generalCount));
        sb.append("------------------------------------------------------------\n");
        sb.append("By Treatment Status:\n");
        sb.append(String.format("  * WAITING               : %d%n", waitingCount));
        sb.append(String.format("  * IN TREATMENT          : %d%n", inTreatmentCount));
        sb.append(String.format("  * COMPLETED             : %d%n", completedCount));
        sb.append("------------------------------------------------------------\n");
        sb.append("Category x Status Matrix (Rows: Urgency, Cols: Status):\n");
        sb.append(String.format("%-12s | %-9s | %-12s | %-9s | %-5s%n",
                "Category", "Waiting", "In Treatment", "Completed", "Total"));
        sb.append("-------------+-----------+--------------+-----------+------\n");

        Urgency[] urgencies = Urgency.values();
        for (int r = 0; r < urgencies.length; r++) {
            int w = categoryStatusMatrix[r][0];
            int t = categoryStatusMatrix[r][1];
            int c = categoryStatusMatrix[r][2];
            sb.append(String.format("%-12s | %-9d | %-12d | %-9d | %-5d%n",
                    urgencies[r].getDisplayName(), w, t, c, (w + t + c)));
        }

        sb.append("------------------------------------------------------------\n");
        sb.append("Distinct Physicians Involved: ");
        sb.append(activeDoctors.isEmpty() ? "None yet" : String.join(", ", activeDoctors));
        sb.append("\n============================================================");
        return sb.toString();
    }
}
