# MediQueue V1.0 — Smart Hospital Emergency & Multi-Queue Management System

> **Tagline:** Prioritize Care. Optimize Queues.  
> **Course:** Programming in Java (B.E. Computer Science Engineering, Chitkara University)  
> **Milestone:** Project Evaluation Milestone 1  

---

## 📌 Problem Statement

In standard hospital outpatient and emergency wings, manual queue handling leads to severe bottlenecks, chaotic patient distribution, and delays in addressing critical emergencies. 

**MediQueue V1.0** solves this with a priority-driven, multithreaded application where patients are registered into urgency queues (`EMERGENCY`, `PRIORITY`, `NORMAL`) and three simulated doctor threads concurrently attend to them following strict medical urgency protocols.

---

## 🌟 Modes of Operation

MediQueue supports **two execution modes**:

1. **Interactive Terminal CLI Mode (Default):**
   - Runs directly in Command Prompt / PowerShell without needing any graphical display.
   - Interactive numbered menu to register patients, view ASCII queue summaries, monitor live doctor thread states, search records, export CSV, and run live multithreading demos.
   - Shows live timestamped logs of thread synchronization (`wait()`, `notifyAll()`, `Thread.sleep()`).
2. **Java Swing GUI Mode (Optional):**
   - Clean, professional healthcare desktop dashboard with color-coded live cards and tables.

---

## 🌟 Key Features

1. **Patient Registration & Validation:**
   - Captures Patient Name, Age, Symptoms, and Urgency Category.
   - Input validation using custom `InvalidPatientException`.
   - Generates auto-incremented primary keys via MySQL.

2. **Three-Tier Priority Queueing:**
   - Separate FIFO queues for `EMERGENCY`, `PRIORITY`, and `NORMAL`.
   - Priority rule: **EMERGENCY > PRIORITY > NORMAL**.
   - Thread-safe atomic dequeueing preventing duplicate assignments.

3. **Autonomous Doctor Simulation (Multithreading):**
   - Exactly three doctor threads (`Doctor 1`, `Doctor 2`, `Doctor 3`) running concurrently.
   - Producer-consumer pattern: Doctor threads automatically sleep (`wait()`) when queues are empty and awaken (`notifyAll()`) upon new patient arrival.
   - Configurable treatment simulation time (`Thread.sleep()`).

4. **Persistence & Crash Recovery (JDBC):**
   - Full MySQL integration using short-lived connections and `PreparedStatement`.
   - Automatic startup recovery: Unfinished `IN_TREATMENT` records from previous crashed sessions are reset to `WAITING` and restored to the queues in registration order.

5. **Reporting & File Handling:**
   - Single-click CSV export of all patient records with RFC 4180 escaping.

---

## 🛠️ Java OOP & Syllabus Concepts Demonstrated

| Syllabus Concept | Implementation in MediQueue |
|---|---|
| **Abstraction** | `Person` abstract class defining common attributes and abstract `getRole()` method. |
| **Inheritance** | `Patient` and `Doctor` both extend `Person`. |
| **Polymorphism** | Overridden `getRole()` returning `"Patient"` or `"Doctor"` at runtime. |
| **Encapsulation** | Private instance fields with getters and setters across all models. |
| **Static Keyword** | `Doctor.doctorCount` counter tracking total instantiated doctors. |
| **Interfaces** | `Runnable` implemented by `DoctorWorker`. |
| **Collections** | `Queue<Patient>` implemented using `LinkedList` for FIFO order; `ArrayList` for records. |
| **Multithreading** | `Thread`, `Runnable`, `start()`, `sleep()`, `join()`, `interrupt()`. |
| **Synchronization** | `synchronized` blocks, `wait()`, `notifyAll()`, producer-consumer model. |
| **Exception Handling** | Custom `InvalidPatientException`, `try-with-resources`, `SQLException`, `NumberFormatException`. |
| **JDBC** | `DriverManager`, `Connection`, `PreparedStatement`, `ResultSet`, generated keys. |
| **File I/O & Streams** | `BufferedWriter`, `FileWriter`, Java Stream API & Lambdas for sorting and CSV generation. |

---

## 📁 Project Structure

```text
mediqueue/
├── .gitignore
├── config.example.properties     # Template configuration for MySQL credentials
├── compile.bat                   # Batch script to compile all classes
├── run.bat                       # Launch Terminal CLI mode (Default)
├── run-gui.bat                   # Launch Swing GUI mode (Optional)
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
│   │   ├── Main.java             # Entry point (CLI & GUI routing)
│   │   ├── cli/
│   │   │   └── HospitalCLI.java  # Interactive Terminal Menu & ASCII UI
│   │   ├── database/
│   │   │   ├── DatabaseConnection.java
│   │   │   └── PatientDAO.java
│   │   ├── exception/
│   │   │   └── InvalidPatientException.java
│   │   ├── gui/
│   │   │   └── HospitalDashboard.java
│   │   ├── model/
│   │   │   ├── Doctor.java
│   │   │   ├── Patient.java
│   │   │   ├── PatientStatus.java
│   │   │   ├── Person.java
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

## 🚀 How to Run in Terminal

### Step 1: Launch MediQueue (Terminal Mode)
Double-click `run.bat` or run:
```powershell
.\run.bat
```

You will see:
```text
========================================================================
     MediQueue V1.0 — Hospital Emergency & Queue Management System      
                Prioritize Care. Optimize Queues.                       
========================================================================

======================== MAIN MENU ========================
  [1] Register New Patient (Emergency / Priority / Normal)
  [2] View Current Waiting Queues & Summary
  [3] View Live Doctor Status (3 Threads)
  [4] View All Patient Records & Treatment History
  [5] Search Patients by Name or ID
  [6] Export Patient Records to CSV File
  [7] Run Automated Multithreading & Priority Demo (For Viva!)
  [8] Exit MediQueue
===========================================================
👉 Enter your choice (1-8):
```

### Step 2: (Optional) If Professor Asks for GUI
Double-click `run-gui.bat` or run:
```powershell
.\run-gui.bat
```
Both modes share the exact same underlying multithreading engine and JDBC database layer!

---

## 🎯 Viva Demonstration Guide (Terminal Mode)

1. **Option 7 — Run Automated Multithreading Demo:**  
   Select `7`. The system immediately enqueues 5 patients with mixed urgencies. Watch the terminal logs show:
   - Doctor 1, 2, and 3 simultaneously pick up patients.
   - Emergency patients jump ahead of waiting Normal/Priority patients.
2. **Option 2 & 3 — Check Real-Time States:**  
   View the ASCII queue breakdown and doctor statuses to demonstrate producer-consumer in real time.
3. **Explain Multithreading Concepts:**
   - **`synchronized getNextPatient()`**: Atomic dequeue prevents duplicate patient assignment.
   - **`wait()`**: Doctors sleep when queues are empty without burning CPU cycles.
   - **`notifyAll()`**: New patient registrations immediately wake waiting doctors.
   - **`Thread.sleep(10000)`**: Treatment simulation runs outside the queue lock so all 3 doctors work concurrently.
