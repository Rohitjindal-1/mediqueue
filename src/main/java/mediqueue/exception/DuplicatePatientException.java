package mediqueue.exception;

/**
 * DuplicatePatientException — Custom checked exception thrown when a patient ID
 * already exists in the system or appears twice during CSV import.
 *
 * Demonstrates:
 *   - Custom checked exception (extends Exception)
 *   - serialVersionUID
 *   - 'throw' and 'throws' error propagation
 */
public class DuplicatePatientException extends Exception {

    private static final long serialVersionUID = 1L;
    private final int duplicateId;

    public DuplicatePatientException(int duplicateId, String message) {
        super(message);
        this.duplicateId = duplicateId;
    }

    public DuplicatePatientException(String message) {
        this(-1, message);
    }

    public int getDuplicateId() {
        return duplicateId;
    }
}
