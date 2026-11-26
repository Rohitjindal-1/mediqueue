package mediqueue.model;

/**
 * PatientStatus — Enum representing the lifecycle of a patient in the system.
 * 
 * WAITING      → Patient is registered and waiting in a queue.
 * IN_TREATMENT → A doctor has picked up this patient and is treating them.
 * COMPLETED    → Treatment is finished.
 * 
 * Java Concepts: Enum with a display-friendly label.
 */
public enum PatientStatus {
    WAITING("Waiting"),
    IN_TREATMENT("In Treatment"),
    COMPLETED("Completed");

    private final String displayName;

    PatientStatus(String displayName) {
        this.displayName = displayName;
    }

    /**
     * Returns a human-readable label for the GUI.
     */
    public String getDisplayName() {
        return displayName;
    }
}
