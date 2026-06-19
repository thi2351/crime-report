CREATE TABLE citizen_case_links (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    subject_lookup_key TEXT NOT NULL,
    case_id UUID NOT NULL REFERENCES report_cases(id) ON DELETE CASCADE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (subject_lookup_key, case_id)
);

CREATE INDEX idx_citizen_case_links_lookup_key ON citizen_case_links(subject_lookup_key);
CREATE INDEX idx_citizen_case_links_case_id ON citizen_case_links(case_id);

-- Backfill using stub key format (must match StubSubjectLookupKeyDeriver)
INSERT INTO citizen_case_links (subject_lookup_key, case_id)
SELECT 'stub-subject:' || citizen_user_id::text, id
FROM report_cases
WHERE citizen_user_id IS NOT NULL;

ALTER TABLE report_cases DROP COLUMN citizen_user_id;
DROP INDEX IF EXISTS idx_report_cases_citizen_user_id;
