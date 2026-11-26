package mediqueue.model;

/**
 * Urgency — Enum representing patient urgency categories.
 * 
 * EMERGENCY > PRIORITY > NORMAL
 * 
 * Each urgency has a numeric level used for sorting:
 *   EMERGENCY = 1 (highest priority)
 *   PRIORITY  = 2
 *   NORMAL    = 3 (lowest priority)
 * 
 * Java Concepts: Enum, fields, constructor, getter.
 */
public enum Urgency {
    EMERGENCY(1),
    PRIORITY(2),
    NORMAL(3);

    private final int level;

    // Enum constructor — called once per constant
    Urgency(int level) {
        this.level = level;
    }

    /**
     * Returns the priority level (lower number = higher priority).
     */
    public int getLevel() {
        return level;
    }
}
