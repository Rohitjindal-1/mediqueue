package mediqueue.model;

/**
 * TreatmentMode — Operating mode for doctor treatment simulation.
 * 
 * AUTOMATIC: Doctors simulate treatment for 30 seconds using Thread.sleep(),
 *            then complete automatically.
 * MANUAL   : Doctors receive patients automatically, but remain assigned in
 *            IN_TREATMENT state until the operator selects "Complete Treatment
 *            Manually" from the menu.
 */
public enum TreatmentMode {
    AUTOMATIC("Automatic (30s Timer)"),
    MANUAL("Manual Demonstration");

    private final String displayName;

    TreatmentMode(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }
}
