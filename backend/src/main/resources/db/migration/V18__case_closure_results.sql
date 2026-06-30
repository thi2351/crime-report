CREATE TABLE case_closure_results (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    case_id UUID NOT NULL REFERENCES report_cases(id),
    closure_sequence INT NOT NULL,
    closure_type VARCHAR(32) NOT NULL,
    description_text TEXT NOT NULL,
    status_at_close VARCHAR(50) NOT NULL,
    file_name VARCHAR(500),
    mime_type VARCHAR(255),
    file_size BIGINT,
    storage_bucket VARCHAR(255),
    storage_key VARCHAR(1000),
    published_by UUID NOT NULL REFERENCES users(id),
    published_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    superseded_at TIMESTAMPTZ,
    UNIQUE (case_id, closure_sequence)
);

CREATE UNIQUE INDEX idx_case_closure_results_active_case
    ON case_closure_results (case_id)
    WHERE superseded_at IS NULL;

CREATE INDEX idx_case_closure_results_case_seq
    ON case_closure_results (case_id, closure_sequence DESC);

CREATE TABLE case_closure_attachments (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    case_id UUID NOT NULL REFERENCES report_cases(id),
    uploaded_by UUID NOT NULL REFERENCES users(id),
    file_name VARCHAR(500) NOT NULL,
    mime_type VARCHAR(255) NOT NULL,
    file_size BIGINT NOT NULL,
    storage_bucket VARCHAR(255) NOT NULL,
    storage_key VARCHAR(1000) NOT NULL,
    upload_status VARCHAR(32) NOT NULL,
    upload_expires_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_case_closure_attachments_case_id ON case_closure_attachments (case_id);
