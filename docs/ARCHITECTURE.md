# MediQueue — Architecture & Design

## 1. System Overview

MediQueue is a desktop hospital emergency and multi-queue management simulation built using **Java Swing**, **Core Java Multithreading**, and **MySQL via JDBC**.

It operates on the **Producer-Consumer Design Pattern**:
- **Producer:** Front-desk registration (Swing GUI) creates patient records in MySQL and enqueues them into in-memory priority queues.
- **Consumer:** Three independent Doctor worker threads concurrently pull patients according to urgency rules and simulate treatments.

---

## 2. Architecture Diagram

```mermaid
flowchart TD
    subgraph UI ["Presentation Layer (Java Swing)"]
        GUI["HospitalDashboard (JFrame)"]
        Cards["Summary Cards"]
        DocCards["Doctor Status Cards"]
        Table["Patient Records JTable"]
        Form["Registration Form"]
    end

    subgraph ServiceLayer ["Service & Coordination Layer"]
        Service["HospitalService"]
        Worker["SwingWorker (Async DB & CSV)"]
    end

    subgraph CoreEngine ["Multithreading & Queue Engine"]
        HQ["HospitalQueue (Synchronized)"]
        EQ["Emergency Queue (FIFO)"]
        PQ["Priority Queue (FIFO)"]
        NQ["Normal Queue (FIFO)"]
        D1["DoctorWorker 1 (Thread)"]
        D2["DoctorWorker 2 (Thread)"]
        D3["DoctorWorker 3 (Thread)"]
    end

    subgraph Persistence ["Data Access Layer (JDBC)"]
        DAO["PatientDAO"]
        Conn["DatabaseConnection (DriverManager)"]
        MySQL[("MySQL Server: mediqueue_db")]
    end

    Form -->|Register Patient| Worker
    Worker -->|Validate & Persist| Service
    Service -->|Insert Record| DAO
    DAO -->|PreparedStatement| Conn
    Conn --> MySQL
    Service -->|addPatient + notifyAll| HQ
    HQ --> EQ
    HQ --> PQ
    HQ --> NQ

    D1 -->|getNextPatient wait/poll| HQ
    D2 -->|getNextPatient wait/poll| HQ
    D3 -->|getNextPatient wait/poll| HQ

    D1 -->|Update Status| Service
    D2 -->|Update Status| Service
    D3 -->|Update Status| Service

    Service -->|SwingUtilities.invokeLater| GUI
    GUI --> Cards
    GUI --> DocCards
    GUI --> Table
```

---

## 3. Object-Oriented Class Hierarchy

```mermaid
classDiagram
    class Person {
        <<abstract>>
        -String name
        -int age
        +getName() String
        +getAge() int
        +getRole()* String
    }

    class Patient {
        -int patientId
        -String symptoms
        -Urgency urgency
        -PatientStatus status
        -String assignedDoctor
        -LocalDateTime registeredAt
        -LocalDateTime treatmentStartedAt
        -LocalDateTime treatmentCompletedAt
        +getRole() String
        +getPatientId() int
        +getStatus() PatientStatus
    }

    class Doctor {
        -int doctorId
        -boolean available
        -Patient currentPatient
        -static int doctorCount
        +getRole() String
        +isAvailable() boolean
        +static getDoctorCount() int
    }

    Person <|-- Patient : Inheritance
    Person <|-- Doctor : Inheritance

    class Runnable {
        <<interface>>
        +run()* void
    }

    class DoctorWorker {
        -Doctor doctor
        -HospitalQueue hospitalQueue
        -DoctorUpdateListener listener
        +run() void
    }

    Runnable <|.. DoctorWorker : Implements
    DoctorWorker --> Doctor : Has-a
    DoctorWorker --> HospitalQueue : Consumes from
```

---

## 4. Multithreading & Synchronization Mechanics

### A. Critical Section & Mutual Exclusion
All modifications to `emergencyQueue`, `priorityQueue`, and `normalQueue` are wrapped inside `synchronized` methods within `HospitalQueue`.
- **Atomic Dequeue:** Only one doctor thread can evaluate and poll from queues at any given moment. This strictly prevents race conditions and ensures no two doctors ever receive the same patient.

### B. Producer-Consumer Coordination
- When all queues are empty, calling `getNextPatient()` executes `wait()` within a `while` loop (guarding against spurious wakeups). The doctor thread releases the object lock and suspends execution.
- When `registerPatient()` enqueues a new patient, `notifyAll()` wakes all sleeping doctor threads to compete fairly for the newly available task.

### C. Non-Locking Treatment Simulation
- Once a doctor thread retrieves a patient and atomically transitions status to `IN_TREATMENT`, the queue lock is released immediately.
- `DoctorWorker` suspends on `manualCompletionLock.wait()` **outside** the queue lock with zero busy-waiting until the operator clicks **Complete** (or triggers CLI Option 12), which calls `notifyAll()`. This lets the other two doctors treat patients concurrently.
