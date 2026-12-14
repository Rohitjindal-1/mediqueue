# MediQueue — Smart Hospital Emergency & Multi-Queue Management System

> **Tagline:** Prioritize Care. Optimize Queues.  
> **Evaluation:** CE-4 Final Java Project (Core Java, Java Swing, MySQL & JDBC)  
> **Repository:** https://github.com/lakshya-thakral/MediQueue.git

---

## 1. Project Introduction

**MediQueue** is a Core Java desktop application for hospital emergency triage and multi-queue patient management. It supports both a **Java Swing Dashboard** (`--gui`) and an **Interactive Terminal CLI** (default), backed by **MySQL via JDBC** with automatic in-memory fallback when the database is offline.

Patients are placed into three category-specific FIFO queues (`EMERGENCY`, `PRIORITY`, `NORMAL` / General) while three concurrent doctor threads treat patients simultaneously using synchronized producer-consumer coordination.

---

## 2. Problem Statement

Traditional hospital reception desks often manage patient admissions manually or using a single first-come-first-served queue. This causes:
- Life-threatening emergencies waiting behind routine checkups
- Race conditions or duplicate assignments when multiple doctors attend patients concurrently
- Lack of live visibility into doctor availability, queue backlogs, and category-wise hospital statistics

---

## 3. Objectives

1. Enforce strict triage priority (**Emergency > Priority > General/Normal**) while preserving **FIFO ordering** within each category.
2. Coordinate **3 concurrent doctor threads** safely without race conditions, duplicate patient assignments, deadlocks, or busy-waiting.
3. Provide complete **MySQL JDBC CRUD** persistence (`Create`, `Read`, `Update`, `Delete`) with protections against modifying patients currently under treatment.
4. Deliver live **Stream API analytics**, **CSV import/export** with validation, and a responsive **navy-teal-white Swing healthcare dashboard**.

---

## 4. Key Features

- **Patient Registration & Validation:** Auto-generated or optional custom Patient ID with duplicate ID detection (`DuplicatePatientException`) and input validation (`InvalidPatientException`).
- **Multi-Queue Triage Engine:** Three synchronized FIFO queues (`EMERGENCY`, `PRIORITY`, `NORMAL`) ensuring critical patients are always picked first.
- **Concurrent Doctor Simulation:** 3 independent `DoctorWorker` threads (`Dr. Sharma`, `Dr. Verma`, `Dr. Patel`) using `wait()` / `notifyAll()` and operator-driven manual treatment completion (from both GUI cards and CLI).
- **Complete Patient CRUD & Protections:** Search, filter by urgency/status, sort via Stream API, edit details (with automatic queue re-prioritization if urgency changes), and delete records—strictly blocking edits/deletes on `IN_TREATMENT` patients.
- **Analytics & Reporting (Stream API):** Real-time snapshot totals, average age, distinct doctors, and a 3×3 Category × Status multidimensional matrix.
- **CSV Import & Export:** RFC 4180 CSV export (`FileWriter`/`BufferedWriter`) and validated CSV import (`FileReader`/`BufferedReader`) with duplicate and malformed-row summary reporting.
- **Graceful Shutdown & Crash Recovery:** Cleanly interrupts/joins doctor threads on exit and resets unfinished `IN_TREATMENT` records back to `WAITING` on startup.

---

## 5. Technologies Used

- **Language:** Core Java (JDK 26 compatible; uses standard Java 17+ / Core Java APIs)
- **GUI:** Java Swing (`javax.swing`, `java.awt`)
- **Database:** MySQL 8.0 + JDBC (`mysql-connector-j-8.0.33.jar`)
- **File I/O:** Java Character Streams (`FileReader`, `BufferedReader`, `FileWriter`, `BufferedWriter`)
- **Build & Run:** Batch scripts (`compile.bat`, `run-gui.bat`, `run.bat`)

---

## 6. Project Architecture

MediQueue follows a layered architecture using the **Producer-Consumer** pattern:
- **Presentation Layer (`mediqueue.gui`, `mediqueue.cli`):** `HospitalDashboard` (Swing UI + `SwingWorker` + `SwingUtilities.invokeLater`) and `HospitalCLI`.
- **Service & Analytics Layer (`mediqueue.service`):** `HospitalService` coordinates `HashMap` ID indexing, `HashSet` duplicate detection, DAO persistence, threads, and `AnalyticsService`.
- **Queue & Threading Layer (`mediqueue.queue`, `mediqueue.threads`):** `HospitalQueue` (`QueueOperations`) and `DoctorWorker` (`Runnable`).
- **Persistence Layer (`mediqueue.database`):** `DatabaseConnection` and `PatientDAO` using parameterized `PreparedStatement` and `try-with-resources`.

---

## 7. Class & Package Structure

```text
MediQueue/
├── .gitignore
├── compile.bat
├── run.bat                                # Launch Terminal CLI mode
├── run-gui.bat                            # Launch Java Swing GUI mode
├── config.example.properties              # Safe template for MySQL config
├── database/
│   └── hospital.sql                       # Non-destructive MySQL schema script
├── docs/
│   ├── ARCHITECTURE.md
│   ├── FUTURE_SCOPE.md
│   └── TEST_CASES.md
├── TEST_CASES.md                          # Detailed 17-case verification report
├── CHANGELOG.md
├── lib/
│   └── mysql-connector-j-8.0.33.jar
└── src/
    ├── main/java/mediqueue/
    │   ├── Main.java                      # Application entry point (--gui or CLI)
    │   ├── cli/
    │   │   └── HospitalCLI.java           # Terminal menu interface
    │   ├── database/
    │   │   ├── DatabaseConnection.java    # JDBC connection loader/tester
    │   │   └── PatientDAO.java            # Parameterized JDBC CRUD operations
    │   ├── exception/
    │   │   ├── DuplicatePatientException.java
    │   │   ├── InvalidPatientException.java
    │   │   └── PatientOperationException.java
    │   ├── gui/
    │   │   └── HospitalDashboard.java     # Navy/Teal/White Swing dashboard
    │   ├── model/
    │   │   ├── Doctor.java
    │   │   ├── Identifiable.java
    │   │   ├── Patient.java
    │   │   ├── PatientReport.java
    │   │   ├── PatientStatus.java
    │   │   ├── Person.java
    │   │   └── Urgency.java
    │   ├── queue/
    │   │   ├── HospitalQueue.java
    │   │   └── QueueOperations.java
    │   ├── service/
    │   │   ├── AnalyticsService.java      # Stream API analytics, filter & sort
    │   │   └── HospitalService.java       # Central controller & thread manager
    │   ├── threads/
    │   │   └── DoctorWorker.java          # Concurrent doctor Runnable
    │   └── util/
    │       ├── CSVExporter.java
    │       ├── CSVImporter.java
    │       └── CSVImportResult.java
    └── test/java/mediqueue/test/
        └── HospitalSimulationTest.java    # 17 automated verification test cases
```

---

## 8. Database Design

Database: `mediqueue_db` | Table: `patients`

| Column | Type | Constraints / Notes |
|---|---|---|
| `patient_id` | `INT` | `AUTO_INCREMENT PRIMARY KEY` |
| `name` | `VARCHAR(100)` | `NOT NULL` |
| `age` | `INT` | `NOT NULL`, `CHECK (age > 0 AND age <= 150)` |
| `symptoms` | `TEXT` | `NOT NULL` |
| `urgency` | `VARCHAR(20)` | `NOT NULL DEFAULT 'NORMAL'`, `CHECK IN ('EMERGENCY','PRIORITY','NORMAL')` |
| `status` | `VARCHAR(20)` | `NOT NULL DEFAULT 'WAITING'`, `CHECK IN ('WAITING','IN_TREATMENT','COMPLETED')` |
| `assigned_doctor` | `VARCHAR(100)` | Nullable |
| `registered_at` | `DATETIME` | `NOT NULL DEFAULT CURRENT_TIMESTAMP` |
| `treatment_started_at` | `DATETIME` | Nullable |
| `treatment_completed_at` | `DATETIME` | Nullable |

---

## 9. Java Syllabus Concepts Implemented

| Syllabus Area | Implementation in MediQueue |
|---|---|
| **OOP (Classes, Inheritance, Polymorphism, Abstraction)** | Abstract `Person`, subclasses `Patient` and `Doctor`, interfaces `Identifiable`, `QueueOperations`, `Runnable`, `Comparable<Patient>`, `static doctorCount`, `this` & `super` |
| **Collections & Generics** | `ArrayList`, `LinkedList`/`Queue<Patient>`, `HashMap<Integer, Patient>`, `HashSet<Integer>`, `Iterator` (`removePatientById`), `Comparable`/`Comparator`, generic `filterList`/`sortList` |
| **Multithreading & Synchronization** | 3 `DoctorWorker` threads, `synchronized` queue methods, `wait()`/`notifyAll()` inside guarded `while` loops, `start()`, `sleep()`, `join()`, `interrupt()`, `SwingUtilities.invokeLater()`, `SwingWorker` |
| **JDBC & MySQL** | `DriverManager`, `Connection`, `PreparedStatement`, `ResultSet`, `executeQuery()`, `executeUpdate()`, generated keys, `try-with-resources` |
| **Lambda Expressions & Stream API** | `AnalyticsService` using `filter()`, `map()`, `mapToInt()`, `sorted()`, `count()`, `distinct()`, `Collectors.groupingBy()`, method references |
| **File Handling** | `CSVExporter` (`FileWriter`/`BufferedWriter`) and `CSVImporter` (`FileReader`/`BufferedReader`) with validation summary |
| **Exception Handling** | Checked `InvalidPatientException` & `DuplicatePatientException`, unchecked `PatientOperationException`, `try/catch/finally`, multi-catch, `throw`/`throws` |
| **Additional Concepts** | `StringBuilder` (CSV & report formatting), wrapper classes (`Integer`, `Long`, `Double`), multidimensional array (`int[3][3]` Category × Status matrix) |

---

## 10. Installation & MySQL Setup Instructions

1. Ensure **Java JDK** (tested on JDK 26.0.1) and **MySQL Server 8.0** are installed, and `lib/mysql-connector-j-8.0.33.jar` is present.
2. Run `database/hospital.sql` in MySQL Workbench or MySQL Shell:
   ```sql
   SOURCE database/hospital.sql;
   ```
3. Copy `config.example.properties` to `config.properties` in the project root and fill in your local MySQL credentials (never commit `config.properties`).
4. *(Optional Branding)* Place a PNG logo at `assets/mediqueue-logo.png` to display it in the Swing dashboard header and taskbar icon.

---

## 11. Compilation & Execution Commands

### Using Batch Scripts (Windows)
```bat
compile.bat
run-gui.bat
```
Or for Terminal CLI mode:
```bat
run.bat
```

### Using Direct `javac` / `java` Commands (PowerShell)
```powershell
# Compile main sources
if (Test-Path out) { Remove-Item -Recurse -Force out }
New-Item -ItemType Directory -Path out | Out-Null
$files = Get-ChildItem -Recurse -Path src\main\java -Filter *.java | ForEach-Object { $_.FullName }
javac -Xlint:-this-escape -d out -cp "lib\mysql-connector-j-8.0.33.jar" $files

# Run Swing GUI
java -cp "out;lib\mysql-connector-j-8.0.33.jar" mediqueue.Main --gui

# Run Terminal CLI
java -cp "out;lib\mysql-connector-j-8.0.33.jar" mediqueue.Main

# Compile and run automated test suite (with MySQL tests)
javac -Xlint:-this-escape -d out -cp "out;lib\mysql-connector-j-8.0.33.jar" src\test\java\mediqueue\test\HospitalSimulationTest.java
java -cp "out;lib\mysql-connector-j-8.0.33.jar" mediqueue.test.HospitalSimulationTest --with-db
```

---

## 12. Actual Test Results

Executed `mediqueue.test.HospitalSimulationTest --with-db` on JDK 26.0.1 with local MySQL 8.0:

- **Result:** **17 / 17 PASSED** (16 functional/DB test cases + Swing Dashboard EDT smoke test).
- Verified: valid registration, invalid input rejection, duplicate ID rejection, Emergency > Priority > General priority, FIFO ordering, 3-doctor concurrency, zero duplicate assignment across 60 concurrent patients, double-completion guard, patient update + re-prioritization, patient deletion, edit/delete block during treatment, MySQL connectivity, MySQL persistence across restart, CSV export, CSV import with invalid/duplicate rows, Stream API analytics, and graceful shutdown.
- Full breakdown available in [TEST_CASES.md](TEST_CASES.md).

---

## 13. Team Members

| Name | Roll Number |
|---|---|
| Rohit | 2510990280 |
| Lakshay | 2510990643 |
| Divyam | 2510990820 |
| Shivam | 2510990789 |
