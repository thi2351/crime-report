-- Schema cleanup cutover:
-- - stop dual-read / dual-write on deprecated assignment columns
-- - tighten invariants on the surviving model
-- - drop deprecated tables and columns
--
-- Intentionally retained:
-- - report_cases.incident_location (Grafana / analytics seed dependency)

-- One active PRIMARY assignment per case.
CREATE UNIQUE INDEX IF NOT EXISTS uq_case_assignments_active_primary
    ON case_assignments (case_id)
    WHERE removed_at IS NULL
      AND assignment_role = 'PRIMARY';

-- Missing foreign keys on dispatch audit snapshots.
ALTER TABLE case_dispatch_audits
    ADD CONSTRAINT fk_case_dispatch_audits_assigned_officer
        FOREIGN KEY (assigned_officer_id) REFERENCES users(id);

ALTER TABLE case_dispatch_audits
    ADD CONSTRAINT fk_case_dispatch_audits_assigned_unit
        FOREIGN KEY (assigned_unit_id) REFERENCES police_units(id);

-- Harden unconstrained live enum-like columns.
ALTER TABLE users
    ADD CONSTRAINT chk_users_account_type
        CHECK (LOWER(account_type) IN ('citizen', 'internal'));

ALTER TABLE officer_jurisdictions
    ADD CONSTRAINT chk_officer_jurisdictions_scope_level
        CHECK (scope_level IN ('ALL', 'PROVINCE', 'WARD'));

ALTER TABLE crime_categories
    ADD CONSTRAINT chk_crime_categories_default_urgency_level
        CHECK (
            default_urgency_level IS NULL
            OR default_urgency_level IN ('LOW', 'MEDIUM', 'HIGH', 'CRITICAL')
        );

ALTER TABLE report_cases
    ADD CONSTRAINT chk_report_cases_status
        CHECK (
            status IN (
                'NEW',
                'VERIFYING',
                'WAITING_FOR_TRANSFER',
                'TRANSFERRED_TO_INVESTIGATION',
                'RESOLVED',
                'SPAM'
            )
        ),
    ADD CONSTRAINT chk_report_cases_urgency_level
        CHECK (
            urgency_level IS NULL
            OR urgency_level IN ('LOW', 'MEDIUM', 'HIGH', 'CRITICAL')
        );

ALTER TABLE evidence_files
    ADD CONSTRAINT chk_evidence_files_upload_status
        CHECK (
            upload_status IN ('PendingUpload', 'Uploaded', 'Expired', 'Deleted')
        ),
    ADD CONSTRAINT chk_evidence_files_uploader_type
        CHECK (
            uploader_type IN ('CITIZEN', 'INTERNAL')
        );

ALTER TABLE case_closure_results
    ADD CONSTRAINT chk_case_closure_results_closure_type
        CHECK (closure_type IN ('RESOLVED', 'SPAM'));

ALTER TABLE case_closure_attachments
    ADD CONSTRAINT chk_case_closure_attachments_upload_status
        CHECK (
            upload_status IN ('PendingUpload', 'Uploaded', 'Linked')
        );

ALTER TABLE urgency_level_thresholds
    ADD CONSTRAINT chk_urgency_level_thresholds_level
        CHECK (
            urgency_level IN ('LOW', 'MEDIUM', 'HIGH', 'CRITICAL')
        );

ALTER TABLE case_events
    ADD CONSTRAINT chk_case_events_source
        CHECK (
            source IN ('WEB_APP', 'MOBILE_APP', 'SYSTEM', 'JOB', 'API')
        ),
    ADD CONSTRAINT chk_case_events_severity
        CHECK (
            severity IN ('INFO', 'WARNING', 'CRITICAL')
        );

-- Drop deprecated structures after the runtime cutover.
ALTER TABLE report_cases
    DROP COLUMN primary_officer_id,
    DROP COLUMN anonymity_acknowledged_at;

ALTER TABLE evidence_files
    DROP COLUMN checksum,
    DROP COLUMN last_reconciled_at;

DROP TABLE case_status_histories;
DROP TABLE unit_shifts;
