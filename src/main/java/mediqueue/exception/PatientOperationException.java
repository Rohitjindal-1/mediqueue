package mediqueue.exception;

/**
 * PatientOperationException — Custom unchecked exception for invalid runtime operations
 * such as attempting to edit or delete a patient who is currently undergoing treatment.
 *
 * Demonstrates:
 *   - Unchecked exception (extends RuntimeException)
 *   - Contrast between checked (InvalidPatientException) and unchecked exceptions
 */
public class PatientOperationException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public PatientOperationException(String message) {
        super(message);
    }

    public PatientOperationException(String message, Throwable cause) {
        super(message, cause);
    }
}
