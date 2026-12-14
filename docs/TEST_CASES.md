# MediQueue — Test Cases & Verification Report

See also the root [TEST_CASES.md](../TEST_CASES.md).

## Latest Execution Summary (`HospitalSimulationTest --with-db`)

- **Environment:** JDK 26.0.1, MySQL 8.0 (`mediqueue_db`)
- **Result:** **17 / 17 PASSED**

| Test ID | Scenario | Status |
|---|---|---|
| TC-01 | Valid patient registration | PASS |
| TC-02 | Empty or invalid patient details (`InvalidPatientException`) | PASS |
| TC-03 | Duplicate patient ID rejection (`DuplicatePatientException`) | PASS |
| TC-04 | Emergency > Priority > Normal priority order | PASS |
| TC-05 | FIFO ordering within same category | PASS |
| TC-06 | Concurrent 3-doctor treatment & `wait()`/`notifyAll()` | PASS |
| TC-07 | Zero duplicate assignment (60 patients) & double-completion guard | PASS |
| TC-08 | Patient record update & queue re-prioritization | PASS |
| TC-09 | Patient deletion | PASS |
| TC-10 | Prevent edit/deletion while `IN_TREATMENT` | PASS |
| TC-11 | MySQL JDBC connectivity | PASS |
| TC-12 | MySQL persistence across service restart | PASS |
| TC-13 | CSV export with RFC 4180 escaping | PASS |
| TC-14 | CSV import with invalid, malformed & duplicate rows | PASS |
| TC-15 | Stream API analytics report, 3×3 matrix & filtering/sorting | PASS |
| TC-16 | Graceful service & doctor thread shutdown | PASS |
| GUI | Swing `HospitalDashboard` EDT initialization smoke test | PASS |
