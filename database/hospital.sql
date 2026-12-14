-- ============================================================
-- MediQueue — Safe MySQL Database Setup & Migration Script
-- Non-destructive: safe to run on existing databases without data loss.
-- ============================================================

CREATE DATABASE IF NOT EXISTS mediqueue_db;
USE mediqueue_db;

CREATE TABLE IF NOT EXISTS patients (
    patient_id              INT             AUTO_INCREMENT PRIMARY KEY,
    name                    VARCHAR(100)    NOT NULL,
    age                     INT             NOT NULL,
    symptoms                TEXT            NOT NULL,
    urgency                 VARCHAR(20)     NOT NULL DEFAULT 'NORMAL',
    status                  VARCHAR(20)     NOT NULL DEFAULT 'WAITING',
    assigned_doctor         VARCHAR(100)    DEFAULT NULL,
    registered_at           DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
    treatment_started_at    DATETIME        DEFAULT NULL,
    treatment_completed_at  DATETIME        DEFAULT NULL,

    CONSTRAINT chk_age CHECK (age > 0 AND age <= 150),
    CONSTRAINT chk_urgency CHECK (urgency IN ('EMERGENCY', 'PRIORITY', 'NORMAL')),
    CONSTRAINT chk_status CHECK (status IN ('WAITING', 'IN_TREATMENT', 'COMPLETED'))
);

-- Verify existing table structure and row count without modifying data
DESCRIBE patients;
SELECT COUNT(*) AS total_existing_patients FROM patients;
SELECT 'mediqueue_db setup verified successfully!' AS message;
