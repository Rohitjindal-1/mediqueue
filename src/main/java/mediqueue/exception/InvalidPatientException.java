package mediqueue.exception;

/**
 * InvalidPatientException — Custom checked exception for patient validation errors.
 * 
 * Thrown when:
 *   - Patient name is empty or null
 *   - Age is not a valid positive number
 *   - Symptoms field is empty
 *   - Urgency category is not selected
 * 
 * Demonstrates:
 *   - Custom exception class
 *   - Extending Exception (checked exception)
 *   - serialVersionUID for proper serialization
 *   - 'throw' and 'throws' keywords
 */
public class InvalidPatientException extends Exception {

    private static final long serialVersionUID = 1L;

    /**
     * Creates an InvalidPatientException with a descriptive error message.
     * 
     * @param message description of what validation failed
     */
    public InvalidPatientException(String message) {
        super(message);
    }
}
