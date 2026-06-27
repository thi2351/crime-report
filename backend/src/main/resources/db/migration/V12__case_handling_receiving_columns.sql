-- Distinguish intake receiving unit from current handling unit; rename officer pointer ahead of multi-staff assignments.

ALTER TABLE report_cases
    ADD COLUMN receiving_unit_id UUID REFERENCES police_units(id);

ALTER TABLE report_cases RENAME COLUMN assigned_unit_id TO handling_unit_id;
ALTER TABLE report_cases RENAME COLUMN assigned_officer_id TO primary_officer_id;

ALTER TABLE report_cases DROP CONSTRAINT IF EXISTS fk_report_cases_assigned_unit;
ALTER TABLE report_cases
    ADD CONSTRAINT fk_report_cases_handling_unit
        FOREIGN KEY (handling_unit_id) REFERENCES police_units(id);

DROP INDEX IF EXISTS idx_report_cases_assigned_unit_status;
CREATE INDEX idx_report_cases_handling_unit_status
    ON report_cases (handling_unit_id, status);

UPDATE report_cases
SET receiving_unit_id = handling_unit_id
WHERE handling_unit_id IS NOT NULL
  AND receiving_unit_id IS NULL;
