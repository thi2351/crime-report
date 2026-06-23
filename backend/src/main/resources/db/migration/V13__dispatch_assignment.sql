-- Story 8.3: auto-dispatch assignment flag + audit trail

ALTER TABLE report_cases
    ADD COLUMN auto_assigned BOOLEAN NOT NULL DEFAULT FALSE;

CREATE TABLE case_dispatch_audits (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    case_id             UUID NOT NULL REFERENCES report_cases(id),
    duty_shift_id       UUID REFERENCES duty_shifts(id),
    assigned_officer_id UUID,
    assigned_unit_id    UUID,
    reason              TEXT NOT NULL,
    open_case_count     INTEGER,
    created_at          TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_case_dispatch_audits_case_id ON case_dispatch_audits(case_id);
