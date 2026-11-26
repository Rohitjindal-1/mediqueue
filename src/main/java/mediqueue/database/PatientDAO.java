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
 * Uses:
 *   - PreparedStatement to prevent SQL injection
 *   - Try-with-resources to automatically close connections
 *   - Short-lived connection model
 */
public class PatientDAO {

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

    public boolean insertPatient(Patient patient) throws SQLException {
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(INSERT_PATIENT,
                     Statement.RETURN_GENERATED_KEYS)) {

            pstmt.setString(1, patient.getName());
            pstmt.setInt(2, patient.getAge());
            pstmt.setString(3, patient.getSymptoms());
            pstmt.setString(4, patient.getUrgency().name());
            pstmt.setString(5, patient.getStatus().name());
            pstmt.setTimestamp(6, Timestamp.valueOf(patient.getRegisteredAt()));

            int rowsAffected = pstmt.executeUpdate();
            if (rowsAffected > 0) {
                try (ResultSet generatedKeys = pstmt.getGeneratedKeys()) {
                    if (generatedKeys.next()) {
                        patient.setPatientId(generatedKeys.getInt(1));
                    }
                }
                return true;
            }
            return false;
        }
    }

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

    public int resetInTreatmentPatients() throws SQLException {
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(RESET_IN_TREATMENT)) {
            return pstmt.executeUpdate();
        }
    }

    private Patient mapResultSetToPatient(ResultSet rs) throws SQLException {
        int patientId = rs.getInt("patient_id");
        String name = rs.getString("name");
        int age = rs.getInt("age");
        String symptoms = rs.getString("symptoms");
        Urgency urgency = Urgency.valueOf(rs.getString("urgency"));
        PatientStatus status = PatientStatus.valueOf(rs.getString("status"));
        String assignedDoctor = rs.getString("assigned_doctor");

        LocalDateTime registeredAt = toLocalDateTime(rs.getTimestamp("registered_at"));
        LocalDateTime treatmentStartedAt = toLocalDateTime(rs.getTimestamp("treatment_started_at"));
        LocalDateTime treatmentCompletedAt = toLocalDateTime(rs.getTimestamp("treatment_completed_at"));

        return new Patient(patientId, name, age, symptoms, urgency, status,
                assignedDoctor, registeredAt, treatmentStartedAt, treatmentCompletedAt);
    }

    private LocalDateTime toLocalDateTime(Timestamp ts) {
        return (ts != null) ? ts.toLocalDateTime() : null;
    }
}
