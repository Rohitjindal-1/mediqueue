# MediQueue — Test Cases & Verification Report

This document records the automated and verified test results for **MediQueue** executed via `mediqueue.test.HospitalSimulationTest --with-db` on **JDK 26.0.1** and **MySQL 8.0**.

---

## Summary Table

| Test ID | Test Scenario | Expected Result | Observed Result | Status |
|---|---|---|---|---|
| **TC-01** | Valid patient registration | Patient validated, assigned positive ID, indexed in `HashMap` & `HospitalQueue` | Registered `Aarav Mehta` (Age 28, `PRIORITY`), indexed and retrievable by ID | **PASS** |
| **TC-02** | Empty or invalid patient details | Reject empty/numeric-only name, negative age, empty symptoms, null urgency via `InvalidPatientException` | All 5 invalid inputs threw `InvalidPatientException` cleanly | **PASS** |
| **TC-03** | Duplicate patient ID | Reject duplicate explicit ID via `DuplicatePatientException` using `HashSet` | Registering duplicate ID `#501` threw `DuplicatePatientException` | **PASS** |
| **TC-04** | Emergency patient priority | `EMERGENCY` dequeued before `PRIORITY`, before `NORMAL` | Enqueued `NORMAL` -> `PRIORITY` -> `EMERGENCY`; dequeued `EMERGENCY` -> `PRIORITY` -> `NORMAL` | **PASS** |
| **TC-05** | FIFO ordering within a category | Patients in same urgency category served in arrival order | Enqueued `#201`, `#202`, `#203` (`PRIORITY`); dequeued `#201`, `#202`, `#203` | **PASS** |
| **TC-06** | Concurrent treatment by multiple doctors | 3 `DoctorWorker` threads treat 3 patients concurrently | `3 / 3` doctors entered `TREATING PATIENT` state concurrently | **PASS** |
| **TC-07** | Prevention of duplicate assignment & double completion | 60 concurrent patients assigned to 3 doctors with 0 duplicates; second completion rejected | `60 / 60` unique IDs assigned; second `completeDoctorTreatmentManually()` returned `null` | **PASS** |
| **TC-08** | Patient record update | Update waiting patient name/age/symptoms/urgency and move queue on urgency change | Updated `#` moved from `NORMAL` queue to `EMERGENCY` queue | **PASS** |
| **TC-09** | Patient deletion | Eligible patient deleted from service index and waiting queue | `deletePatient()` returned `true`, patient removed from `HashMap` and queue | **PASS** |
| **TC-10** | Prevention of edit/deletion during treatment | Block edit and delete when patient status is `IN_TREATMENT` | Both `editPatient()` and `deletePatient()` threw `PatientOperationException` | **PASS** |
| **TC-11** | MySQL database connectivity | Load `config.properties` and verify live JDBC connection | `DatabaseConnection.testConnection()` returned `true` against `mediqueue_db` | **PASS** |
| **TC-12** | Data persistence after restarting | Patient persisted in MySQL is retrievable by a fresh `HospitalService` instance | Inserted patient reloaded cleanly in new `HospitalService` instance (cleaned up afterward) | **PASS** |
| **TC-13** | CSV export | Write patient records with RFC 4180 escaping via `FileWriter` / `BufferedWriter` | Exported 1 record with quoted commas and quotes to CSV | **PASS** |
| **TC-14** | CSV import with invalid & duplicate records | Import valid rows, reject malformed/invalid rows, skip duplicate IDs via `HashSet` | 5 rows parsed -> `1` imported, `2` duplicates skipped, `2` invalid/malformed rejected | **PASS** |
| **TC-15** | Correct Stream API statistics | Compute totals, status/urgency counts, average age, distinct doctors, 3×3 matrix, filter/sort | All Stream counts, `40.0` avg age, `2` distinct doctors, `int[3][3]` matrix, and sort verified | **PASS** |
| **TC-16** | Graceful application & thread shutdown | `shutdown()` stops queue and doctor threads without marking unfinished patient `COMPLETED` | `service.isRunning() == false`, `queue.isShutdown() == true`, patient not marked `COMPLETED` | **PASS** |
| **GUI** | Swing `HospitalDashboard` EDT initialization | Construct and pack Swing dashboard safely on Event Dispatch Thread | Dashboard initialized and packed cleanly on EDT with no exceptions | **PASS** |

---

## Observed Command Output

```text
==================================================================
  MediQueue -- Automated Verification & Test Suite
==================================================================
[TC-01] Valid patient registration... PASSED
[TC-02] Empty or invalid patient details... PASSED
[TC-03] Duplicate patient ID rejection... PASSED
[TC-04] Emergency patient priority (EMERGENCY > PRIORITY > NORMAL)... PASSED
[TC-05] FIFO ordering within same category... PASSED
[TC-06] Concurrent 3-doctor treatment & wait/notifyAll... PASSED (3/3 doctors treating concurrently)
[TC-07] Zero duplicate assignment (60 patients) & double-completion guard... PASSED
[TC-08] Patient record update & queue re-prioritization... PASSED
[TC-09] Patient deletion from records & queue... PASSED
[TC-10] Prevent edit/deletion while patient is IN_TREATMENT... PASSED
[TC-13] CSV patient export with escaping... PASSED
[TC-14] CSV import with valid, invalid, malformed, and duplicate rows... PASSED
[TC-15] Stream API analytics report & filtering/sorting... PASSED
[TC-16] Graceful service & doctor thread shutdown... PASSED
[GUI] Swing HospitalDashboard EDT initialization... PASSED
[TC-11] MySQL JDBC connectivity... [DATABASE] Configuration loaded successfully
PASSED
[TC-12] MySQL persistence across service restart... [DATABASE] Configuration loaded successfully
PASSED

------------------------------------------------------------------
TEST SUMMARY: 17 / 17 PASSED
==================================================================
```
