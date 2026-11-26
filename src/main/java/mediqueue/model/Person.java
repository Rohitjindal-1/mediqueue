package mediqueue.model;

/**
 * Person — Abstract base class for Patient and Doctor.
 * 
 * Demonstrates:
 *   - Abstraction (abstract class with an abstract method)
 *   - Encapsulation (private fields, public getters)
 *   - Inheritance (Patient and Doctor extend this)
 *   - Polymorphism (getRole() is overridden in subclasses)
 *   - Constructor chaining with 'this' keyword
 * 
 * This class cannot be instantiated directly — you must create
 * a Patient or Doctor object instead.
 */
public abstract class Person {

    // Private fields — encapsulation
    private String name;
    private int age;

    /**
     * Constructor — initializes name and age.
     * 
     * @param name the person's name
     * @param age  the person's age
     */
    public Person(String name, int age) {
        this.name = name;   // 'this' distinguishes the field from the parameter
        this.age = age;
    }

    // ===== Getters (Encapsulation) =====

    public String getName() {
        return name;
    }

    public int getAge() {
        return age;
    }

    // ===== Setters =====

    public void setName(String name) {
        this.name = name;
    }

    public void setAge(int age) {
        this.age = age;
    }

    /**
     * Abstract method — must be implemented by every subclass.
     * This is how polymorphism works: calling getRole() on a Person
     * reference will return "Patient" or "Doctor" depending on the
     * actual object type at runtime.
     * 
     * @return the role of this person (e.g., "Patient" or "Doctor")
     */
    public abstract String getRole();

    /**
     * toString() — useful for console logging and debugging.
     */
    @Override
    public String toString() {
        return getRole() + " [name=" + name + ", age=" + age + "]";
    }
}
