# MediQueue — Future Scope & Version 2.0 Roadmap

The following features have been intentionally reserved for **Version 2.0** as part of the semester milestone evaluation plan:

---

## 1. Security & Authentication
- **User Role-Based Access Control (RBAC):** Login portal separating Front Desk Operators, Doctors, and Hospital Administrators.
- **Password Encryption:** BCrypt password hashing and session token verification.

## 2. Advanced Clinical & Queue Management
- **Doctor Specialization Matching:** Routing patients to doctors based on department (Cardiology, Orthopedics, Pediatrics, Trauma).
- **Dynamic Priority Escalation:** Automatic promotion of `NORMAL` or `PRIORITY` patients if their waiting time exceeds a predefined threshold.
- **Estimated Waiting Time Prediction:** Machine learning / statistical model predicting wait time based on average treatment durations.

## 3. Hospital Administration & Finance
- **Billing & Payment Processing:** Invoice generation and automated insurance billing upon treatment completion.
- **Prescription & Pharmacy Integration:** Electronic prescription generation linked to a hospital inventory management database.
- **Bed & Ward Management:** In-patient admission and ICU bed allocation.

## 4. Analytics & Communication
- **Real-Time Data Visualization:** JFreeChart dashboards showing peak rush hours, average treatment times, and doctor utilization rates.
- **SMS & Email Alerts:** Automated notifications sent to patients updating them on queue position.
- **CSV / Excel Bulk Import:** Importing batches of patient records or historical triage datasets.
