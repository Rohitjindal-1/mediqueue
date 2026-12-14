package mediqueue.model;

/**
 * Urgency — Enum representing patient urgency categories.
 *
 * EMERGENCY > PRIORITY > NORMAL (General)
 *
 * Each urgency has a numeric level used for sorting:
 *   EMERGENCY = 1 (highest priority)
 *   PRIORITY  = 2
 *   NORMAL    = 3 (general / lowest priority)
 */
public enum Urgency {
    EMERGENCY(1, "Emergency"),
    PRIORITY(2, "Priority"),
    NORMAL(3, "General");

    private final int level;
    private final String displayName;

    Urgency(int level, String displayName) {
        this.level = level;
        this.displayName = displayName;
    }

    /**
     * Returns the priority level (lower number = higher priority).
     */
    public int getLevel() {
        return level;
    }

    /**
     * Returns a user-friendly category label.
     */
    public String getDisplayName() {
        return displayName;
    }

    /**
     * Parses a string into an Urgency value, accepting "GENERAL" as an alias for NORMAL.
     */
    public static Urgency fromString(String value) {
        if (value == null) {
            throw new IllegalArgumentException("Urgency value cannot be null.");
        }
        String normalized = value.trim().toUpperCase();
        if ("GENERAL".equals(normalized)) {
            return NORMAL;
        }
        return Urgency.valueOf(normalized);
    }
}
