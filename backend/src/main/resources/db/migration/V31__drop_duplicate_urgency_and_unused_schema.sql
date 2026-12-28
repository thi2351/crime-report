-- Cut over urgency reads to urgency_answers, then drop unused columns and indexes.

UPDATE report_cases
SET urgency_answers = jsonb_build_object(
        'HAS_WEAPON', has_weapon,
        'IS_HAPPENING_NOW', is_happening_now,
        'HAS_INJURED_PEOPLE', has_injured_people
    )
WHERE urgency_answers IS NULL;

UPDATE evidence_files
SET upload_status = 'Expired'
WHERE upload_status = 'Deleted';

ALTER TABLE evidence_files
    DROP CONSTRAINT IF EXISTS chk_evidence_files_upload_status;

ALTER TABLE evidence_files
    ADD CONSTRAINT chk_evidence_files_upload_status
        CHECK (upload_status IN ('PendingUpload', 'Uploaded', 'Expired'));

ALTER TABLE report_cases
    DROP COLUMN has_weapon,
    DROP COLUMN is_happening_now,
    DROP COLUMN has_injured_people,
    DROP COLUMN auto_assigned;

ALTER TABLE report_cases
    ADD CONSTRAINT chk_report_cases_urgency_status
        CHECK (urgency_status IS NULL OR urgency_status = 'Preliminary');

ALTER TABLE crime_categories
    ADD CONSTRAINT chk_crime_categories_default_department_type
        CHECK (
            default_department_type IS NULL
            OR btrim(default_department_type) <> ''
        );

DROP INDEX IF EXISTS idx_police_units_location;

ALTER TABLE police_units
    DROP COLUMN location;

ALTER TABLE case_events
    DROP COLUMN IF EXISTS correlation_id,
    DROP COLUMN IF EXISTS request_id;

DROP INDEX IF EXISTS idx_case_note_versions_note_id;
DROP INDEX IF EXISTS idx_case_closure_results_case_seq;
