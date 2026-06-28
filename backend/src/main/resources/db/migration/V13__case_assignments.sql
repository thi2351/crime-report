CREATE TABLE case_assignments (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    case_id UUID NOT NULL REFERENCES report_cases(id) ON DELETE CASCADE,
    user_id UUID NOT NULL REFERENCES users(id),
    assignment_role TEXT NOT NULL CHECK (assignment_role IN ('PRIMARY', 'SUPPORTING')),
    added_by_user_id UUID NOT NULL REFERENCES users(id),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    removed_at TIMESTAMPTZ
);

CREATE UNIQUE INDEX uq_case_assignments_active_user
    ON case_assignments (case_id, user_id)
    WHERE removed_at IS NULL;

CREATE INDEX idx_case_assignments_case_active
    ON case_assignments (case_id)
    WHERE removed_at IS NULL;
