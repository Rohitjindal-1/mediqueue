package mediqueue.service;

import mediqueue.model.Patient;
import mediqueue.model.PatientReport;
import mediqueue.model.PatientStatus;
import mediqueue.model.Urgency;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Predicate;
import java.util.stream.Collectors;

/**
 * AnalyticsService — Stream API & Lambda-powered reporting, filtering, and sorting.
 *
 * Operates exclusively on defensive snapshots of patient collections so that
 * concurrent doctor threads never cause ConcurrentModificationException.
 *
 * Demonstrates:
 *   - Java Stream API: filter(), map(), mapToInt(), sorted(), count(), distinct(), collect()
 *   - Lambda expressions and method references
 *   - Generic reusable helper methods
 *   - Multidimensional array matrix for category-wise statistics
 */
public class AnalyticsService {

    public enum SortOption {
        NEWEST_FIRST("Newest First"),
        PRIORITY_FIFO("Priority (Urgency > FIFO)"),
        ID_ASC("Patient ID (Asc)"),
        NAME_ASC("Name (A-Z)"),
        AGE_DESC("Age (High-Low)");

        private final String label;

        SortOption(String label) {
            this.label = label;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    /**
     * Generates a complete analytics report from a safe snapshot of patients.
     */
    public PatientReport generateReport(Collection<Patient> patients) {
        // Defensive snapshot to safely process concurrently modified data
        List<Patient> snapshot = (patients == null)
                ? new ArrayList<>()
                : new ArrayList<>(patients);

        long total = snapshot.stream().count();
        long emergency = snapshot.stream().filter(p -> p.getUrgency() == Urgency.EMERGENCY).count();
        long priority = snapshot.stream().filter(p -> p.getUrgency() == Urgency.PRIORITY).count();
        long general = snapshot.stream().filter(p -> p.getUrgency() == Urgency.NORMAL).count();

        long waiting = snapshot.stream().filter(p -> p.getStatus() == PatientStatus.WAITING).count();
        long inTreatment = snapshot.stream().filter(p -> p.getStatus() == PatientStatus.IN_TREATMENT).count();
        long completed = snapshot.stream().filter(p -> p.getStatus() == PatientStatus.COMPLETED).count();

        double averageAge = snapshot.stream()
                .mapToInt(Patient::getAge)
                .average()
                .orElse(0.0);

        List<String> activeDoctors = snapshot.stream()
                .map(Patient::getAssignedDoctor)
                .filter(Objects::nonNull)
                .map(String::trim)
                .filter(name -> !name.isEmpty())
                .distinct()
                .sorted()
                .collect(Collectors.toList());

        Map<Urgency, Long> categoryCounts = new EnumMap<>(Urgency.class);
        Map<Urgency, Long> grouped = snapshot.stream()
                .filter(p -> p.getUrgency() != null)
                .collect(Collectors.groupingBy(Patient::getUrgency, Collectors.counting()));
        for (Urgency u : Urgency.values()) {
            categoryCounts.put(u, grouped.getOrDefault(u, 0L));
        }

        // Multidimensional array: 3 Urgencies x 3 Statuses
        int[][] matrix = new int[3][3];
        for (Patient p : snapshot) {
            if (p.getUrgency() != null && p.getStatus() != null) {
                matrix[p.getUrgency().ordinal()][p.getStatus().ordinal()]++;
            }
        }

        return new PatientReport(
                total, emergency, priority, general,
                waiting, inTreatment, completed,
                averageAge, activeDoctors, categoryCounts, matrix
        );
    }

    /**
     * Filters and sorts a patient snapshot using Stream API, lambdas, and method references.
     */
    public List<Patient> searchFilterAndSort(Collection<Patient> patients,
                                             String query,
                                             Urgency urgencyFilter,
                                             PatientStatus statusFilter,
                                             SortOption sortOption) {
        List<Patient> snapshot = (patients == null)
                ? new ArrayList<>()
                : new ArrayList<>(patients);

        String q = (query == null) ? "" : query.trim().toLowerCase();

        Predicate<Patient> matchesQuery = p -> q.isEmpty()
                || (p.getName() != null && p.getName().toLowerCase().contains(q))
                || String.valueOf(p.getPatientId()).contains(q)
                || (p.getSymptoms() != null && p.getSymptoms().toLowerCase().contains(q));

        Predicate<Patient> matchesUrgency = p -> urgencyFilter == null || p.getUrgency() == urgencyFilter;
        Predicate<Patient> matchesStatus = p -> statusFilter == null || p.getStatus() == statusFilter;

        Comparator<Patient> comparator = getComparator(sortOption);

        return snapshot.stream()
                .filter(matchesQuery.and(matchesUrgency).and(matchesStatus))
                .sorted(comparator)
                .collect(Collectors.toList());
    }

    public Comparator<Patient> getComparator(SortOption option) {
        if (option == null) {
            option = SortOption.NEWEST_FIRST;
        }
        switch (option) {
            case PRIORITY_FIFO:
                return Comparator.naturalOrder();
            case ID_ASC:
                return Comparator.comparingInt(Patient::getPatientId);
            case NAME_ASC:
                return Comparator.comparing(Patient::getName, String.CASE_INSENSITIVE_ORDER)
                        .thenComparingInt(Patient::getPatientId);
            case AGE_DESC:
                return Comparator.comparingInt(Patient::getAge).reversed()
                        .thenComparingInt(Patient::getPatientId);
            case NEWEST_FIRST:
            default:
                return Comparator.comparing(
                        Patient::getRegisteredAt,
                        Comparator.nullsLast(Comparator.reverseOrder())
                ).thenComparing(Comparator.comparingInt(Patient::getPatientId).reversed());
        }
    }

    /**
     * Generic reusable method to filter any collection by a Predicate.
     */
    public static <T> List<T> filterList(Collection<T> items, Predicate<T> predicate) {
        if (items == null || predicate == null) {
            return new ArrayList<>();
        }
        return items.stream()
                .filter(predicate)
                .collect(Collectors.toList());
    }

    /**
     * Generic reusable method to sort any collection using a Comparator.
     */
    public static <T> List<T> sortList(Collection<T> items, Comparator<? super T> comparator) {
        if (items == null) {
            return new ArrayList<>();
        }
        return items.stream()
                .sorted(comparator)
                .collect(Collectors.toList());
    }
}
