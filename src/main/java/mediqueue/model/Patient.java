package mediqueue.model;

import java.time.LocalDateTime;

/**
 * Patient — Represents a patient in the MediQueue system.
 * 
 * Extends Person (inheritance) and overrides getRole() (polymorphism).
 * 
 * Demonstrates:
 *   - Inheritance (extends Person)
 *   - Polymorphism (overrides getRole())
 *   - Encapsulation (private fields with getters/setters)
 *   - 'this' and 'super' keywords
 *   - Constructor calling super()
 * 
 * The patientId is set after the database insert returns the auto-generated key.
 */
public class Patient extends Person implements Identifiable, Comparable<Patient> {

    // ===== Private Fields =====
    private int patientId;                          // Set from DB auto-increment
    private String symptoms;
    private Urgency urgency;
    private PatientStatus status;
    private String assignedDoctor;                  // Name of the doctor treating this patient
    private LocalDateTime registeredAt;
    private LocalDateTime treatmentStartedAt;
    private LocalDateTime treatmentCompletedAt;

    /**
     * Constructor for creating a NEW patient (before DB insert).
     * patientId will be set later after the database assigns one.
     * 
     * @param name     patient's name
     * @param age      patient's age
     * @param symptoms description of symptoms
     * @param urgency  urgency category (EMERGENCY, PRIORITY, NORMAL)
     */
    public Patient(String name, int age, String symptoms, Urgency urgency) {
        super(name, age);           // Call Person's constructor
        this.symptoms = symptoms;
        this.urgency = urgency;
        this.status = PatientStatus.WAITING;
        this.assignedDoctor = null;
        this.registeredAt = LocalDateTime.now();
        this.treatmentStartedAt = null;
        this.treatmentCompletedAt = null;
    }

    /**
     * Constructor for loading an EXISTING patient from the database.
     * All fields including patientId and timestamps are provided.
     */
    public Patient(int patientId, String name, int age, String symptoms,
                   Urgency urgency, PatientStatus status, String assignedDoctor,
                   LocalDateTime registeredAt, LocalDateTime treatmentStartedAt,
                   LocalDateTime treatmentCompletedAt) {
        super(name, age);
        this.patientId = patientId;
        this.symptoms = symptoms;
        this.urgency = urgency;
        this.status = status;
        this.assignedDoctor = assignedDoctor;
        this.registeredAt = registeredAt;
        this.treatmentStartedAt = treatmentStartedAt;
        this.treatmentCompletedAt = treatmentCompletedAt;
    }

    @Override
    public int getId() {
        return patientId;
    }

    /**
     * Natural ordering for triage:
     *   1. Urgency level (EMERGENCY < PRIORITY < NORMAL)
     *   2. Registration timestamp (FIFO within the same urgency)
     *   3. Patient ID tiebreaker
     */
    @Override
    public int compareTo(Patient other) {
        if (other == null) {
            return -1;
        }
        int u1 = (this.urgency != null) ? this.urgency.getLevel() : Integer.MAX_VALUE;
        int u2 = (other.urgency != null) ? other.urgency.getLevel() : Integer.MAX_VALUE;
        int cmp = Integer.compare(u1, u2);
        if (cmp != 0) {
            return cmp;
        }
        if (this.registeredAt != null && other.registeredAt != null) {
            cmp = this.registeredAt.compareTo(other.registeredAt);
            if (cmp != 0) {
                return cmp;
            }
        }
        return Integer.compare(this.patientId, other.patientId);
    }

    // ===== Polymorphism — overriding the abstract method =====

    @Override
    public String getRole() {
        return "Patient";
    }

    // ===== Getters =====

    public int getPatientId() {
        return patientId;
    }

    public String getSymptoms() {
        return symptoms;
    }

    public Urgency getUrgency() {
        return urgency;
    }

    public PatientStatus getStatus() {
        return status;
    }

    public String getAssignedDoctor() {
        return assignedDoctor;
    }

    public LocalDateTime getRegisteredAt() {
        return registeredAt;
    }

    public LocalDateTime getTreatmentStartedAt() {
        return treatmentStartedAt;
    }

    public LocalDateTime getTreatmentCompletedAt() {
        return treatmentCompletedAt;
    }

    // ===== Setters =====

    public void setPatientId(int patientId) {
        this.patientId = patientId;
    }

    public void setSymptoms(String symptoms) {
        this.symptoms = symptoms;
    }

    public void setUrgency(Urgency urgency) {
        this.urgency = urgency;
    }

    public void setStatus(PatientStatus status) {
        this.status = status;
    }

    public void setAssignedDoctor(String assignedDoctor) {
        this.assignedDoctor = assignedDoctor;
    }

    public void setRegisteredAt(LocalDateTime registeredAt) {
        this.registeredAt = registeredAt;
    }

    public void setTreatmentStartedAt(LocalDateTime treatmentStartedAt) {
        this.treatmentStartedAt = treatmentStartedAt;
    }

    public void setTreatmentCompletedAt(LocalDateTime treatmentCompletedAt) {
        this.treatmentCompletedAt = treatmentCompletedAt;
    }

    // ===== toString — useful for console logs =====

    @Override
    public String toString() {
        return "Patient [ID=" + patientId
                + ", name=" + getName()
                + ", age=" + getAge()
                + ", urgency=" + urgency
                + ", status=" + status
                + "]";
    }
}
