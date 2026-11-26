package mediqueue.database;

import mediqueue.model.Patient;
import mediqueue.model.PatientStatus;
import mediqueue.model.Urgency;

import java.sql.*;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * PatientDAO — Data Access Object for patient CRUD operations.
 * 
 * All database operations use:
 *   - PreparedStatement (prevents SQL injection — NEVER concatenate user input!)
 *   - Try-with-resources (auto-closes Connection, PreparedStatement, ResultSet)
 *   - Short-lived connections (safe for multithreaded doctor access)
 * 
 * Demonstrates:
 *   - JDBC PreparedStatement and ResultSet
 *   - executeQuery() for SELECT
 *   - executeUpdate() for INSERT/UPDATE
 *   - Generated keys (auto-increment patient_id)
 *   - SQLException handling
 *   - Try-with-resources
 */
public class PatientDAO {

    // ===== SQL Queries as constants =====

    private static final String INSERT_PATIENT =
            "INSERT INTO patients (name, age, symptoms, urgency, status, registered_at) " +
            "VALUES (?, ?, ?, ?, ?, ?)";

    private static final String SELECT_ALL_PATIENTS =
            "SELECT * FROM patients ORDER BY registered_at DESC";

    private static final String SELECT_BY_STATUS =
            "SELECT * FROM patients WHERE status = ? ORDER BY registered_at ASC";

    private static final String UPDATE_TREATMENT_START =
            "UPDATE patients SET status = ?, assigned_doctor = ?, treatment_started_at = ? " +
            "WHERE patient_id = ?";

    private static final String UPDATE_TREATMENT_COMPLETE =
            "UPDATE patients SET status = ?, treatment_completed_at = ? " +
            "WHERE patient_id = ?";

    private static final String RESET_IN_TREATMENT =
            "UPDATE patients SET status = 'WAITING', assigned_doctor = NULL, " +
            "treatment_started_at = NULL WHERE status = 'IN_TREATMENT'";

    private static final String SEARCH_PATIENTS =
            "SELECT * FROM patients WHERE name LIKE ? OR CAST(patient_id AS CHAR) LIKE ? " +
            "ORDER BY registered_at DESC";

    private static final String COUNT_COMPLETED =
            "SELECT COUNT(*) FROM patients WHERE status = 'COMPLETED'";

    // ================================================================
    // INSERT — Create a new patient record
    // ================================================================

    /**
     * Inserts a new patient into the database and sets the auto-generated patient_id.
     * 
     * @param patient the Patient object to save
     * @return true if insert succeeded
     * @throws SQLException if the database operation fails
     */
    public boolean insertPatient(Patient patient) throws SQLException {
        // Try-with-resources: Connection and PreparedStatement auto-close when done
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(INSERT_PATIENT,
                     Statement.RETURN_GENERATED_KEYS)) {

            // Set parameters using ? placeholders (prevents SQL injection)
            pstmt.setString(1, patient.getName());
            pstmt.setInt(2, patient.getAge());
            pstmt.setString(3, patient.getSymptoms());
            pstmt.setString(4, patient.getUrgency().name());          // Enum → String
            pstmt.setString(5, patient.getStatus().name());
            pstmt.setTimestamp(6, Timestamp.valueOf(patient.getRegisteredAt()));

            int rowsAffected = pstmt.executeUpdate();

            if (rowsAffected > 0) {
                // Retrieve the auto-generated patient_id
                try (ResultSet generatedKeys = pstmt.getGeneratedKeys()) {
                    if (generatedKeys.next()) {
                        patient.setPatientId(generatedKeys.getInt(1));
                    }
                }

                String timestamp = java.time.LocalTime.now().toString().substring(0, 8);
                System.out.println("[" + timestamp + "] [DATABASE] Patient '" + patient.getName()
                        + "' saved with ID: " + patient.getPatientId());
                return true;
            }
            return false;
        }
    }

    // ================================================================
    // SELECT — Retrieve patient records
    // ================================================================

    /**
     * Retrieves ALL patient records from the database.
     * 
     * @return list of all patients, ordered by registration time (newest first)
     * @throws SQLException if the database operation fails
     */
    public List<Patient> getAllPatients() throws SQLException {
        List<Patient> patients = new ArrayList<>();

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(SELECT_ALL_PATIENTS);
             ResultSet rs = pstmt.executeQuery()) {

            while (rs.next()) {
                patients.add(mapResultSetToPatient(rs));
            }
        }
        return patients;
    }

    /**
     * Retrieves patients filtered by status (e.g., all WAITING patients).
     * 
     * @param status the PatientStatus to filter by
     * @return list of patients with the given status, in registration order
     * @throws SQLException if the database operation fails
     */
    public List<Patient> getPatientsByStatus(PatientStatus status) throws SQLException {
        List<Patient> patients = new ArrayList<>();

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(SELECT_BY_STATUS)) {

            pstmt.setString(1, status.name());

            try (ResultSet rs = pstmt.executeQuery()) {
                while (rs.next()) {
                    patients.add(mapResultSetToPatient(rs));
                }
            }
        }
        return patients;
    }

    /**
     * Searches patients by name or patient ID (partial match).
     * 
     * @param query the search term
     * @return matching patients
     * @throws SQLException if the database operation fails
     */
    public List<Patient> searchPatients(String query) throws SQLException {
        List<Patient> patients = new ArrayList<>();
        String searchPattern = "%" + query + "%";

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(SEARCH_PATIENTS)) {

            pstmt.setString(1, searchPattern);
            pstmt.setString(2, searchPattern);

            try (ResultSet rs = pstmt.executeQuery()) {
                while (rs.next()) {
                    patients.add(mapResultSetToPatient(rs));
                }
            }
        }
        return patients;
    }

    /**
     * Returns the count of COMPLETED patients.
     * 
     * @return number of completed treatments
     * @throws SQLException if the database operation fails
     */
    public int getCompletedCount() throws SQLException {
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(COUNT_COMPLETED);
             ResultSet rs = pstmt.executeQuery()) {

            if (rs.next()) {
                return rs.getInt(1);
            }
            return 0;
        }
    }

    // ================================================================
    // UPDATE — Modify patient treatment status
    // ================================================================

    /**
     * Updates a patient's status to IN_TREATMENT and records the assigned doctor.
     * Called when a doctor picks up a patient from the queue.
     * 
     * @param patientId     the patient's ID
     * @param doctorName    the name of the treating doctor
     * @param startedAt     when treatment began
     * @throws SQLException if the database operation fails
     */
    public void updateTreatmentStarted(int patientId, String doctorName,
                                        LocalDateTime startedAt) throws SQLException {
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(UPDATE_TREATMENT_START)) {

            pstmt.setString(1, PatientStatus.IN_TREATMENT.name());
            pstmt.setString(2, doctorName);
            pstmt.setTimestamp(3, Timestamp.valueOf(startedAt));
            pstmt.setInt(4, patientId);

            pstmt.executeUpdate();
        }
    }

    /**
     * Updates a patient's status to COMPLETED and records the completion time.
     * Called when a doctor finishes treating a patient.
     * 
     * @param patientId     the patient's ID
     * @param completedAt   when treatment finished
     * @throws SQLException if the database operation fails
     */
    public void updateTreatmentCompleted(int patientId,
                                          LocalDateTime completedAt) throws SQLException {
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(UPDATE_TREATMENT_COMPLETE)) {

            pstmt.setString(1, PatientStatus.COMPLETED.name());
            pstmt.setTimestamp(2, Timestamp.valueOf(completedAt));
            pstmt.setInt(3, patientId);

            pstmt.executeUpdate();
        }
    }

    /**
     * Resets all IN_TREATMENT patients back to WAITING status.
     * 
     * Called at application startup to recover from a previous crash.
     * If the app was closed while a doctor was treating a patient,
     * that patient would be stuck as IN_TREATMENT forever — this fixes that.
     * 
     * @return number of patients that were reset
     * @throws SQLException if the database operation fails
     */
    public int resetInTreatmentPatients() throws SQLException {
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(RESET_IN_TREATMENT)) {

            int count = pstmt.executeUpdate();
            if (count > 0) {
                System.out.println("[DATABASE] Reset " + count
                        + " IN_TREATMENT patient(s) back to WAITING");
            }
            return count;
        }
    }

    // ================================================================
    // HELPER — Maps a ResultSet row to a Patient object
    // ================================================================

    /**
     * Converts a single row from the ResultSet into a Patient object.
     * 
     * @param rs the ResultSet positioned at the current row
     * @return a Patient object populated from the database row
     * @throws SQLException if column reading fails
     */
    private Patient mapResultSetToPatient(ResultSet rs) throws SQLException {
        int patientId = rs.getInt("patient_id");
        String name = rs.getString("name");
        int age = rs.getInt("age");
        String symptoms = rs.getString("symptoms");
        Urgency urgency = Urgency.valueOf(rs.getString("urgency"));
        PatientStatus status = PatientStatus.valueOf(rs.getString("status"));
        String assignedDoctor = rs.getString("assigned_doctor");

        // Convert SQL Timestamp → Java LocalDateTime (handling nulls)
        LocalDateTime registeredAt = toLocalDateTime(rs.getTimestamp("registered_at"));
        LocalDateTime treatmentStartedAt = toLocalDateTime(rs.getTimestamp("treatment_started_at"));
        LocalDateTime treatmentCompletedAt = toLocalDateTime(rs.getTimestamp("treatment_completed_at"));

        return new Patient(patientId, name, age, symptoms, urgency, status,
                assignedDoctor, registeredAt, treatmentStartedAt, treatmentCompletedAt);
    }

    /**
     * Safely converts a SQL Timestamp to LocalDateTime (null-safe).
     */
    private LocalDateTime toLocalDateTime(Timestamp ts) {
        return (ts != null) ? ts.toLocalDateTime() : null;
    }
}
