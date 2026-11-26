-- ============================================================
-- MediQueue V1.0 — Database Schema
-- ============================================================
-- Database: mediqueue_db
-- 
-- HOW TO EXECUTE THIS FILE:
--   1. Open MySQL Workbench
--   2. Connect to your local MySQL server
--   3. File → Open SQL Script → select this file (hospital.sql)
--   4. Click the lightning bolt (⚡) icon to execute
--   5. Refresh the Schemas panel to see mediqueue_db
-- ============================================================

-- Create the database (if it doesn't exist)
CREATE DATABASE IF NOT EXISTS mediqueue_db;

-- Switch to the database
USE mediqueue_db;

-- ============================================================
-- patients table — stores all patient records
-- ============================================================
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

    -- Constraints
    CONSTRAINT chk_age CHECK (age > 0 AND age <= 150),
    CONSTRAINT chk_urgency CHECK (urgency IN ('EMERGENCY', 'PRIORITY', 'NORMAL')),
    CONSTRAINT chk_status CHECK (status IN ('WAITING', 'IN_TREATMENT', 'COMPLETED'))
);

-- ============================================================
-- Verify the table was created
-- ============================================================
DESCRIBE patients;

SELECT 'mediqueue_db setup complete!' AS message;
