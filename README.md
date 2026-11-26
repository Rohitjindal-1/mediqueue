# MediQueue V1.0 — Smart Hospital Emergency & Multi-Queue Management System

> **Tagline:** Prioritize Care. Optimize Queues.  
> **Course:** Programming in Java (B.E. Computer Science Engineering, Chitkara University)  
> **Evaluation Mode:** Terminal-based Core Java Application with MySQL & JDBC  

---

## 📌 Problem Statement

In standard hospital outpatient and emergency departments, manual queue handling creates severe bottlenecks, chaotic patient distribution, and life-threatening delays in addressing critical emergencies.

**MediQueue V1.0** provides a priority-driven, multithreaded desktop terminal application where patients are registered into urgency queues (`EMERGENCY`, `PRIORITY`, `NORMAL`) and three simulated doctor threads concurrently attend to them following strict medical urgency protocols.

---

## 🌟 Terminal Application Overview

MediQueue V1.0 runs directly in the VS Code terminal / PowerShell using clean, standard ASCII formatting:

```text
========================================================================
     MediQueue V1.0 -- Hospital Emergency & Queue Management System     
                Prioritize Care. Optimize Queues.                       
========================================================================
Database Status : CONNECTED (MySQL mediqueue_db) / OFFLINE (Fallback)
Active Doctors  : Dr. Sharma (Doc 1), Dr. Verma (Doc 2), Dr. Patel (Doc 3)
========================================================================

Select Treatment Simulation Mode:
  [1] Automatic Mode  : 30-second treatment delay using Thread.sleep()
  [2] Manual Mode     : Doctors stay IN_TREATMENT until manually completed (Option 8)
Enter mode choice (1 or 2) [Default: 1]:
```

### Main Menu Options (1 to 9):
```text
======================== MAIN MENU ========================
  [1] Register New Patient
  [2] View Waiting Queues and Summary
  [3] View Live Doctor Status
  [4] View All Patient Records and Treatment History
  [5] Search Patient by Name or ID
  [6] Export Patient Records to CSV
  [7] Run Automated Multithreading and Priority Demo
  [8] Complete Treatment Manually (Manual Mode)
  [9] Exit Application
===========================================================
```

---

## ⚙️ Treatment Simulation Modes

At startup, the operator chooses between two simulation modes:

1. **Mode 1: Automatic Mode (30-second Timer):**
   - Each doctor simulates care using `Thread.sleep(30000)` (30 seconds).
   - The patient lifecycle strictly follows: `WAITING` -> `IN_TREATMENT` -> `COMPLETED`.
   - After 30 seconds finish, the patient is marked `COMPLETED` and the doctor becomes `AVAILABLE` to pick up the next waiting patient.

2. **Mode 2: Manual Demonstration Mode (Recommended for Viva):**
   - Doctors automatically pick up patients and transition them to `IN_TREATMENT`.
   - Doctors stay assigned to their patients indefinitely without burning CPU (using thread coordination with `wait()`).
   - The operator can inspect the queue, doctor cards, and database at their own pace.
   - To complete treatment, the operator selects **Option 8 (Complete Treatment Manually)** and chooses Doctor 1, 2, or 3.
   - The doctor thread wakes up via `notifyAll()`, finalizes the record, and immediately pulls the next patient from the priority queue.

---

## 🛠️ Java Concepts Demonstrated

| Java Syllabus Topic | MediQueue V1.0 Implementation |
|---|---|
| **Abstraction** | `Person` abstract class defining common attributes and abstract `getRole()` method. |
| **Inheritance** | `Patient` and `Doctor` both extend `Person`. |
| **Polymorphism** | Dynamic method dispatch overriding `getRole()` returning `"Patient"` or `"Doctor"`. |
| **Encapsulation** | Private instance variables with getters/setters across all model classes. |
| **Static Keyword** | `Doctor.doctorCount` counter tracking total instantiated doctors. |
| **Interfaces** | `Runnable` implemented by `DoctorWorker`. |
| **Collections** | `Queue<Patient>` implemented using `LinkedList` for FIFO queues; `ArrayList` for records. |
| **Multithreading** | `Thread`, `Runnable`, `start()`, `sleep()`, `join()`, `interrupt()`. |
| **Synchronization** | `synchronized` methods, `wait()`, `notifyAll()`, producer-consumer model without busy-waiting. |
| **Exception Handling** | Custom `InvalidPatientException` with `serialVersionUID`, `try-with-resources`, `SQLException`. |
| **Database Programming** | `DriverManager`, `Connection`, `PreparedStatement`, `ResultSet`, generated keys. |
| **File I/O & Streams** | `BufferedWriter`, `FileWriter`, Java Stream API & Lambdas for sorting and CSV generation. |

---

## 📁 Project Structure

```text
mediqueue/
├── .gitignore
├── config.example.properties     # Template configuration for MySQL credentials
├── compile.bat                   # Batch script to compile all classes
├── run.bat                       # Launch Terminal CLI mode (Default)
├── run-gui.bat                   # Launch Swing GUI mode (Reserved for V2.0)
├── database/
│   └── hospital.sql              # MySQL database setup script
├── lib/
│   └── mysql-connector-j-8.0.33.jar
├── docs/
│   ├── ARCHITECTURE.md           # System design & Mermaid diagrams
│   ├── TEST_CASES.md             # Formal test execution log
│   └── FUTURE_SCOPE.md           # Roadmap for V2.0 evaluation
├── src/
│   ├── main/java/mediqueue/
│   │   ├── Main.java             # Entry point (CLI default)
│   │   ├── cli/
│   │   │   └── HospitalCLI.java  # Terminal menu & ASCII tables
│   │   ├── database/
│   │   │   ├── DatabaseConnection.java
│   │   │   └── PatientDAO.java
│   │   ├── exception/
│   │   │   └── InvalidPatientException.java
│   │   ├── gui/
│   │   │   └── HospitalDashboard.java (Preserved for V2.0)
│   │   ├── model/
│   │   │   ├── Doctor.java
│   │   │   ├── Patient.java
│   │   │   ├── PatientStatus.java
│   │   │   ├── Person.java
│   │   │   ├── TreatmentMode.java
│   │   │   └── Urgency.java
│   │   ├── queue/
│   │   │   └── HospitalQueue.java
│   │   ├── service/
│   │   │   └── HospitalService.java
│   │   ├── threads/
│   │   │   └── DoctorWorker.java
│   │   └── util/
│   │       └── CSVExporter.java
│   └── test/java/mediqueue/test/
│       └── HospitalSimulationTest.java
```

---

## 🚀 How to Compile and Run in Terminal

### Step 1: Compile the Project
In Windows PowerShell or Command Prompt:
```powershell
.\compile.bat
```
*(Or manually: `javac -d out -cp "lib/mysql-connector-j-8.0.33.jar" src/main/java/mediqueue/**/*.java`)*

### Step 2: Run the Terminal Application
```powershell
.\run.bat
```

### Step 3: (Optional) Connect to MySQL
1. Open MySQL Workbench and execute `database/hospital.sql`.
2. Copy `config.example.properties` to `config.properties` and add your MySQL password:
   ```properties
   db.url=jdbc:mysql://localhost:3306/mediqueue_db
   db.user=root
   db.password=YourActualPasswordHere
   ```
3. Restart `.\run.bat`. The header will confirm `CONNECTED (MySQL mediqueue_db)`.

---

## 🎯 Viva Demonstration Walkthrough (How to Ace It)

1. **Start in Manual Mode:**
   - Launch `.\run.bat` and select `2` (Manual Demonstration Mode).
2. **Demonstrate Priority Rule with Option 7:**
   - Choose `7` (Run Automated Multithreading and Priority Demo).
   - Explain to the examiner:
     - 3 initial patients occupy Dr. Sharma, Dr. Verma, and Dr. Patel concurrently.
     - While all 3 doctors are busy, we register a `NORMAL` patient, then a `PRIORITY` patient, and finally an `EMERGENCY` patient last.
   - Point out that even though the Emergency patient arrived **last**, it is prioritized at the head of the emergency queue.
3. **Demonstrate Manual Completion with Option 8:**
   - Select `8` and choose Doctor 1.
   - Dr. Sharma completes the patient, transitions the status to `COMPLETED`, and immediately pulls the waiting `EMERGENCY` patient!
4. **Demonstrate Thread Safety:**
   - Explain that `getNextPatient()` in `HospitalQueue.java` is `synchronized`, so two doctors can never pull the same patient (atomic dequeue).
   - Point out that the queue lock is **not** held during treatment delay (`Thread.sleep()`), allowing all doctors to work in parallel.
