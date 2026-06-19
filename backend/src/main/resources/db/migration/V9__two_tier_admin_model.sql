-- Vietnam two-tier administrative model (Province → Ward)
-- District tier is demoted to optional legacy; ward_code is now the primary operational tier.

-- Replace district-based index with ward-based index
DROP INDEX IF EXISTS idx_report_cases_district_status_created_at;
CREATE INDEX idx_report_cases_ward_status_created_at
    ON report_cases(ward_code, status, created_at DESC);

-- Migrate any existing DISTRICT-scoped officer jurisdictions to WARD scope.
-- The former district code is promoted into the ward_code slot as the new commune-level code.
-- district_code is kept as a nullable legacy column but cleared for migrated rows.
UPDATE officer_jurisdictions
   SET scope_level   = 'WARD',
       ward_code     = district_code,
       district_code = NULL
 WHERE scope_level = 'DISTRICT';
