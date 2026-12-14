package mediqueue.database;

import mediqueue.model.Patient;
import mediqueue.model.PatientStatus;
import mediqueue.model.Urgency;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * PatientDAO — Data Access Object for complete patient CRUD operations via JDBC.
 *
 * Uses:
 *   - Parameterized PreparedStatements to prevent SQL injection
 *   - Try-with-resources for automatic Connection, PreparedStatement, and ResultSet closure
 *   - Short-lived per-operation connections safe for multithreading
 */
public class PatientDAO {

    private static final String INSERT_PATIENT_AUTO =
            "INSERT INTO patients (name, age, symptoms, urgency, status, assigned_doctor, " +
            "registered_at, treatment_started_at, treatment_completed_at) " +
            "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)";

    private static final String INSERT_PATIENT_WITH_ID =
            "INSERT INTO patients (patient_id, name, age, symptoms, urgency, status, assigned_doctor, " +
            "registered_at, treatment_started_at, treatment_completed_at) " +
            "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";

    private static final String SELECT_ALL_PATIENTS =
            "SELECT * FROM patients ORDER BY registered_at DESC, patient_id DESC";

    private static final String SELECT_BY_ID =
            "SELECT * FROM patients WHERE patient_id = ?";

    private static final String EXISTS_BY_ID =
            "SELECT 1 FROM patients WHERE patient_id = ?";

    private static final String SELECT_BY_STATUS =
            "SELECT * FROM patients WHERE status = ? ORDER BY registered_at ASC, patient_id ASC";

    private static final String UPDATE_PATIENT_DETAILS =
            "UPDATE patients SET name = ?, age = ?, symptoms = ?, urgency = ? " +
            "WHERE patient_id = ? AND status <> 'IN_TREATMENT'";

    private static final String DELETE_PATIENT =
            "DELETE FROM patients WHERE patient_id = ? AND status <> 'IN_TREATMENT'";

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
        if (patient.getPatientId() > 0) {
            return insertPatientWithExplicitId(patient);
        }
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(INSERT_PATIENT_AUTO,
                     Statement.RETURN_GENERATED_KEYS)) {

            bindInsertFields(pstmt, 1, patient);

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

    private boolean insertPatientWithExplicitId(Patient patient) throws SQLException {
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(INSERT_PATIENT_WITH_ID)) {

            pstmt.setInt(1, patient.getPatientId());
            bindInsertFields(pstmt, 2, patient);
            return pstmt.executeUpdate() > 0;
        }
    }

    private void bindInsertFields(PreparedStatement pstmt, int startIndex, Patient patient) throws SQLException {
        pstmt.setString(startIndex, patient.getName());
        pstmt.setInt(startIndex + 1, patient.getAge());
        pstmt.setString(startIndex + 2, patient.getSymptoms());
        pstmt.setString(startIndex + 3, patient.getUrgency().name());
        pstmt.setString(startIndex + 4, patient.getStatus().name());

        if (patient.getAssignedDoctor() != null) {
            pstmt.setString(startIndex + 5, patient.getAssignedDoctor());
        } else {
            pstmt.setNull(startIndex + 5, Types.VARCHAR);
        }

        LocalDateTime regAt = patient.getRegisteredAt() != null ? patient.getRegisteredAt() : LocalDateTime.now();
        pstmt.setTimestamp(startIndex + 6, Timestamp.valueOf(regAt));
        setNullableTimestamp(pstmt, startIndex + 7, patient.getTreatmentStartedAt());
        setNullableTimestamp(pstmt, startIndex + 8, patient.getTreatmentCompletedAt());
    }

    private void setNullableTimestamp(PreparedStatement pstmt, int index, LocalDateTime dt) throws SQLException {
        if (dt != null) {
            pstmt.setTimestamp(index, Timestamp.valueOf(dt));
        } else {
            pstmt.setNull(index, Types.TIMESTAMP);
        }
    }

    public Patient getPatientById(int patientId) throws SQLException {
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(SELECT_BY_ID)) {

            pstmt.setInt(1, patientId);
            try (ResultSet rs = pstmt.executeQuery()) {
                if (rs.next()) {
                    return mapResultSetToPatient(rs);
                }
            }
        }
        return null;
    }

    public boolean existsById(int patientId) throws SQLException {
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(EXISTS_BY_ID)) {

            pstmt.setInt(1, patientId);
            try (ResultSet rs = pstmt.executeQuery()) {
                return rs.next();
            }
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

    public boolean updatePatientDetails(int patientId, String name, int age,
                                        String symptoms, Urgency urgency) throws SQLException {
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(UPDATE_PATIENT_DETAILS)) {

            pstmt.setString(1, name);
            pstmt.setInt(2, age);
            pstmt.setString(3, symptoms);
            pstmt.setString(4, urgency.name());
            pstmt.setInt(5, patientId);
            return pstmt.executeUpdate() > 0;
        }
    }

    public boolean deletePatient(int patientId) throws SQLException {
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(DELETE_PATIENT)) {

            pstmt.setInt(1, patientId);
            return pstmt.executeUpdate() > 0;
        }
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
