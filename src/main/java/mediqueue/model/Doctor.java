package mediqueue.model;

/**
 * Doctor — Represents a doctor in the MediQueue system.
 * 
 * Extends Person (inheritance) and overrides getRole() (polymorphism).
 * 
 * Demonstrates:
 *   - Inheritance (extends Person)
 *   - Polymorphism (overrides getRole())
 *   - Encapsulation (private fields with getters/setters)
 *   - 'static' keyword (doctor count)
 * 
 * Note: The Doctor class is a data model. The actual threading logic
 * is in DoctorWorker (which implements Runnable). This keeps the
 * model layer separate from the threading layer.
 */
public class Doctor extends Person implements Identifiable {

    // Static field — shared across all Doctor instances
    private static int doctorCount = 0;

    // Instance fields
    private final int doctorId;
    private boolean available;
    private Patient currentPatient;     // The patient this doctor is currently treating

    /**
     * Constructor — creates a doctor with an auto-assigned ID.
     * 
     * @param name the doctor's name (e.g., "Doctor 1")
     * @param age  the doctor's age
     */
    public Doctor(String name, int age) {
        super(name, age);
        doctorCount++;                  // Static counter increments for each new doctor
        this.doctorId = doctorCount;
        this.available = true;
        this.currentPatient = null;
    }

    @Override
    public int getId() {
        return doctorId;
    }

    // ===== Polymorphism — overriding the abstract method =====

    @Override
    public String getRole() {
        return "Doctor";
    }

    // ===== Getters =====

    public int getDoctorId() {
        return doctorId;
    }

    public boolean isAvailable() {
        return available;
    }

    public Patient getCurrentPatient() {
        return currentPatient;
    }

    /**
     * Static method — returns how many Doctor objects have been created.
     * Demonstrates the 'static' keyword.
     */
    public static int getDoctorCount() {
        return doctorCount;
    }

    // ===== Setters =====

    public void setAvailable(boolean available) {
        this.available = available;
    }

    public void setCurrentPatient(Patient currentPatient) {
        this.currentPatient = currentPatient;
    }

    // ===== toString =====

    @Override
    public String toString() {
        return "Doctor [ID=" + doctorId
                + ", name=" + getName()
                + ", available=" + available
                + "]";
    }
}
