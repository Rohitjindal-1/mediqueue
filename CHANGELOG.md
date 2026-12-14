# Changelog

## CE-4 Final Evaluation Upgrade

### Added
- **Interfaces & Exceptions:**
  - `mediqueue.model.Identifiable` interface implemented by `Patient` and `Doctor`
  - `mediqueue.queue.QueueOperations` interface implemented by `HospitalQueue`
  - `mediqueue.exception.DuplicatePatientException` (checked) and `mediqueue.exception.PatientOperationException` (unchecked)
- **Analytics & Reporting (`AnalyticsService`, `PatientReport`):**
  - Java Stream API statistics (`count`, `filter`, `map`, `mapToInt`, `sorted`, `distinct`, `Collectors.groupingBy`) on defensive snapshots
  - 3×3 Category × Status multidimensional array summary and `StringBuilder` formatted report
  - Generic reusable `filterList` and `sortList` helpers
  - Multi-criteria search, urgency/status filtering, and comparator-based sorting
- **CSV Import (`CSVImporter`, `CSVImportResult`):**
  - `FileReader` + `BufferedReader` import supporting both 10-column MediQueue exports and compact 4/5-column CSVs
  - Validation of ID, name, age, symptoms, urgency, malformed rows, and `HashSet<Integer>` duplicate ID detection with detailed summary output
- **Complete Patient CRUD & Queue Sync:**
  - `PatientDAO.getPatientById()`, `existsById()`, `updatePatientDetails()`, `deletePatient()`, and explicit-ID inserts
  - `HospitalQueue.removePatientById()` (using `Iterator.remove()`) and `updateWaitingPatient()`
  - `HospitalService` `HashMap<Integer, Patient>` O(1) lookup index, `HashSet<Integer>` duplicate checks, `editPatient()`, `deletePatient()`, and `importPatientsFromCSV()`
- **Swing GUI & CLI Enhancements:**
  - `HospitalDashboard`: 6 live summary cards, optional Patient ID field, `Simulate Surge` button, per-doctor `Complete` treatment buttons, search/filter/sort toolbar, `Edit Selected` & `Delete Selected` buttons, `Import CSV` button, dedicated `Emergency / Priority / General Queues` tab, `Analytics & Reports` tab, and optional logo support (`assets/mediqueue-logo.png`)
  - `HospitalCLI`: Expanded menu (1–13) covering edit, delete, search/filter, Stream analytics, and CSV import
- **Documentation & Verification:**
  - Expanded `HospitalSimulationTest` to 17 automated checks (including `--with-db` MySQL tests and Swing EDT smoke test)
  - Updated `README.md`, `database/hospital.sql`, `.gitignore`, `TEST_CASES.md`, `VIVA_GUIDE.md`

### Fixed
- Fixed `HospitalService.getAllPatients()` falling back to stale `inMemoryPatients` when MySQL returned an empty table
- Closed race window between `HospitalQueue.getNextPatient()` dequeue and setting `IN_TREATMENT` status so in-treatment patients cannot be edited or deleted mid-transition
- Fixed `DoctorWorker` shutdown path (`signalShutdown()`) so interrupting an active treatment on app exit does not falsely mark unfinished patients as `COMPLETED`
- Thread-safe `CopyOnWriteArrayList` listener management and synchronized `activityLogs` trimming in `HospitalService`
