# MediQueue V1.0 — Smart Hospital Emergency & Multi-Queue Management System

> **Tagline:** Prioritize Care. Optimize Queues.  
> **Course:** Programming in Java (B.E. Computer Science Engineering, Chitkara University)  
> **Evaluation Mode:** Terminal-based Core Java Application with MySQL & JDBC  

---

## 📌 Problem Statement

In standard hospital emergency and outpatient departments, manual queue handling creates severe bottlenecks, erratic patient assignment, and life-threatening delays in attending to critical emergencies.

**MediQueue V1.0** provides an operator-driven, priority-based multithreaded desktop terminal application. Patients are registered into urgency queues (`EMERGENCY`, `PRIORITY`, `NORMAL`) and three simulated doctor threads concurrently attend to them following strict medical urgency protocols.

---

## 🌟 Terminal Application Overview

MediQueue V1.0 launches directly into the main menu without any preliminary mode selection prompts. It uses standard, clean ASCII characters compatible with any Windows PowerShell or Command Prompt:

```text
========================================================================
     MediQueue V1.0 -- Hospital Emergency & Queue Management System     
                Prioritize Care. Optimize Queues.                       
========================================================================
Database Status : CONNECTED (MySQL mediqueue_db) / OFFLINE (Fallback)
Active Doctors  : Dr. Sharma (Doc 1), Dr. Verma (Doc 2), Dr. Patel (Doc 3)
Workflow Mode   : Operator-Driven Manual Patient Treatment
========================================================================
[INIT] Connected to MySQL: YES (mediqueue_db)
[INIT] 3 Doctor threads initialized (Dr. Sharma, Dr. Verma, Dr. Patel).
[INIT] Manual treatment workflow active. Ready for patient management.

======================== MAIN MENU ========================
  [1] Register New Patient
  [2] View Waiting Queues and Summary
  [3] View Live Doctor Status
  [4] View All Patient Records and Treatment History
  [5] Search Patient by Name or ID
  [6] Export Patient Records to CSV
  [7] Run Automated Multithreading and Priority Demo
  [8] Complete Patient Treatment
  [9] Exit Application
===========================================================
Enter your choice (1-9):
```

---

## ⚙️ How Patient Care Works (Manual Treatment Workflow)

1. **Patient Registration:**
   - Patient details are captured and validated (throws custom `InvalidPatientException` if name, age, or urgency are invalid).
   - Saved to MySQL with `WAITING` status (or in-memory if MySQL is offline).
   - Added to the appropriate urgency queue (`EMERGENCY`, `PRIORITY`, or `NORMAL`).
   - Waiting doctor threads are signaled using `notifyAll()`.

2. **Automatic Doctor Assignment:**
   - An available doctor thread wakes up and atomically dequeues the highest-priority patient (`EMERGENCY > PRIORITY > NORMAL`, FIFO within urgency).
   - Doctor transitions patient to `IN_TREATMENT` and updates MySQL.

3. **Persistent Treatment Hold (Zero Busy-Waiting):**
   - The doctor thread suspends execution on a private monitor lock using `wait()`.
   - The patient remains under treatment **indefinitely** without burning CPU.
   - Pressing Enter or selecting other menu options does not complete treatment.

4. **Operator-Driven Completion (Option 8):**
   - The operator chooses **Option 8 (Complete Patient Treatment)**.
   - The system displays only the doctors currently treating patients.
   - The operator enters the Doctor ID (1, 2, or 3).
   - The system prompts for confirmation (`Confirm completion of treatment for Patient #[ID] [Name]? (Y/N): `).
   - Upon confirmation, `signalManualCompletion()` is called:
     - Patient status updates to `COMPLETED` in MySQL.
     - Doctor becomes `AVAILABLE`.
     - Doctor automatically queries the queues and picks up the next waiting patient!
   - Built-in protection prevents completing an idle doctor or completing a patient twice.

---

## 🛠️ Java Syllabus Concepts Demonstrated

| Java Syllabus Topic | MediQueue V1.0 Implementation |
|---|---|
| **Abstraction** | `Person` abstract class defining common attributes and abstract `getRole()` method. |
| **Inheritance** | `Patient` and `Doctor` both extend `Person`. |
| **Polymorphism** | Dynamic method dispatch overriding `getRole()` returning `"Patient"` or `"Doctor"`. |
| **Encapsulation** | Private instance variables with getters/setters across all model classes. |
| **Static Keyword** | `Doctor.doctorCount` counter tracking total instantiated doctors. |
| **Interfaces** | `Runnable` implemented by `DoctorWorker`. |
| **Collections** | `Queue<Patient>` implemented using `LinkedList` for FIFO queues; `ArrayList` for records. |
| **Multithreading** | `Thread`, `Runnable`, `start()`, `join()`, `interrupt()`. |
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
│   │   │   └── Person.java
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

### Step 2: Run the Terminal Application
```powershell
.\run.bat
```

### Step 3: (Optional) Connect to MySQL
1. Open MySQL Workbench and execute `database/hospital.sql`.
2. Copy `config.example.properties` to `config.properties` and add your MySQL root password:
   ```properties
   db.url=jdbc:mysql://localhost:3306/mediqueue_db
   db.user=root
   db.password=YourActualPasswordHere
   ```
3. Restart `.\run.bat`. The header will confirm `CONNECTED (MySQL mediqueue_db)`.

---

## 🎯 Viva Demonstration Walkthrough (How to Ace It)

1. **Launch MediQueue:**
   - Launch `.\run.bat`. The application initializes doctors and directly displays the main menu.
2. **Demonstrate Concurrency & Priority Rule with Option 7:**
   - Choose `7` (Run Automated Multithreading and Priority Demo).
   - Explain to the examiner:
     - 3 initial patients occupy Dr. Sharma, Dr. Verma, and Dr. Patel concurrently.
     - While all 3 doctors are busy, we register a `NORMAL` patient first, then a `PRIORITY` patient, and finally an `EMERGENCY` patient last.
     - Point out that even though the Emergency patient arrived **last**, it is prioritized at the head of the emergency queue.
3. **Demonstrate Doctor Status (Option 3):**
   - Press `3` to display the ASCII table showing all 3 doctors in `TREATING PATIENT` status.
4. **Demonstrate Manual Completion & Auto-Assignment (Option 8):**
   - Select `8` and choose Doctor 1.
   - Confirm completion (`Y`).
   - Doctor 1 marks the current patient `COMPLETED`, updates MySQL, and immediately pulls the waiting `EMERGENCY` patient instead of the Normal patient that arrived earlier!
5. **Demonstrate Double-Completion Protection:**
   - Select `8` again and attempt to complete Doctor 1 immediately. The system cleanly reports that Doctor 1 was already completed or has no active patient.
6. **Demonstrate File Handling & CSV Export (Option 6):**
   - Press `6` to export all records to `exports/`. Open the CSV to demonstrate RFC 4180 escaping and Java stream formatting.
