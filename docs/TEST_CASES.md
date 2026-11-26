# MediQueue V1.0 — Test Case Execution Report

This document records the exact test scenarios executed and validated against **MediQueue V1.0**.

---

## Summary of Results

| Test ID | Test Scenario | Expected Result | Actual Result | Status |
|---|---|---|---|---|
| **TC-01** | Empty patient name validation | Throws `InvalidPatientException` with appropriate message | Caught `InvalidPatientException: Empty name` | ✅ PASS |
| **TC-02** | Invalid negative age validation | Throws `InvalidPatientException: Invalid age` | Caught `InvalidPatientException: Invalid age` | ✅ PASS |
| **TC-03** | Priority Queue Ordering (Reverse order enqueue) | `EMERGENCY` dequeued before `PRIORITY`, before `NORMAL` | Order dequeued: EMERGENCY → PRIORITY → NORMAL | ✅ PASS |
| **TC-04** | 3 Doctor Concurrent Processing | 3 doctors concurrently pick up available patients | All 3 doctors active concurrently without blocking | ✅ PASS |
| **TC-05** | High-load atomic dequeue (60 synthetic patients) | Exactly 60 patients treated, 0 duplicates, 0 dropped | Treated: 60/60, Unique IDs: 60, Duplicate count: 0 | ✅ PASS |
| **TC-06** | Doctor `wait()` on empty queue | Doctor thread enters wait state when no patients in queue | Thread suspended in `wait()` state | ✅ PASS |
| **TC-07** | Doctor `notifyAll()` wakeup | Registering new patient wakes sleeping doctor thread | Doctor woke up immediately and accepted patient | ✅ PASS |
| **TC-08** | CSV Export with Special Characters | CSV correctly escapes commas, quotes, and newlines (RFC 4180) | File generated with correct headers and escaped fields | ✅ PASS |
| **TC-09** | Safe Shutdown Execution | `HospitalQueue.shutdown()` interrupts waiting threads cleanly | All threads terminated safely within timeout | ✅ PASS |
| **TC-10** | Database Offline Fallback | Graceful warning notification without application crash | App operates in in-memory mode, user alerted | ✅ PASS |

---

## Detailed Execution Logs

### Concurrency Stress Test Log Extract:
```text
[02:51:58] [QUEUE] Patient 'Patient-1' (ID: 1) added to NORMAL queue
[02:51:58] [QUEUE] Patient 'Patient-2' (ID: 2) added to PRIORITY queue
[02:51:58] [QUEUE] Patient 'Patient-3' (ID: 3) added to EMERGENCY queue
...
[02:51:58] [QUEUE] Patient 'Patient-3' (ID: 3, EMERGENCY) assigned to Doctor-1
[02:51:58] [QUEUE] Patient 'Patient-6' (ID: 6, EMERGENCY) assigned to Doctor-2
[02:51:58] [QUEUE] Patient 'Patient-9' (ID: 9, EMERGENCY) assigned to Doctor-3
...
PASSED (Treated 60/60 patients across 3 doctors with 0 duplicates)
```
