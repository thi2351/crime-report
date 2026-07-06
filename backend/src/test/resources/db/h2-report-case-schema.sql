CREATE TABLE IF NOT EXISTS report_cases (
    id UUID PRIMARY KEY,
    case_code VARCHAR(255) NOT NULL UNIQUE,
    category_id UUID NOT NULL,
    description VARCHAR(10000) NOT NULL,
    occurred_at TIMESTAMP,
    reported_at TIMESTAMP NOT NULL,
    status VARCHAR(50) NOT NULL,
    has_weapon BOOLEAN NOT NULL DEFAULT FALSE,
    is_happening_now BOOLEAN NOT NULL DEFAULT FALSE,
    has_injured_people BOOLEAN NOT NULL DEFAULT FALSE,
    urgency_score INTEGER,
    urgency_level VARCHAR(50),
    urgency_status VARCHAR(50),
    province_code VARCHAR(50),
    district_code VARCHAR(50),
    ward_code VARCHAR(50),
    address_text VARCHAR(1000),
    reporter_identity_id UUID,
    anonymity_acknowledged_at TIMESTAMP,
    handling_unit_id UUID,
    primary_officer_id UUID,
    receiving_unit_id UUID,
    auto_assigned BOOLEAN NOT NULL DEFAULT FALSE,
    version INTEGER NOT NULL DEFAULT 1,
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL,
    deleted_at TIMESTAMP
);

CREATE TABLE IF NOT EXISTS case_status_histories (
    id UUID PRIMARY KEY,
    case_id UUID NOT NULL,
    from_status VARCHAR(50),
    to_status VARCHAR(50) NOT NULL,
    reason VARCHAR(1000),
    note VARCHAR(1000),
    changed_by UUID,
    changed_at TIMESTAMP NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_case_status_histories_case_changed_at
    ON case_status_histories(case_id, changed_at DESC);

CREATE TABLE IF NOT EXISTS citizen_case_links (
    id UUID PRIMARY KEY,
    subject_lookup_key VARCHAR(255) NOT NULL,
    case_id UUID NOT NULL,
    created_at TIMESTAMP NOT NULL,
    UNIQUE (subject_lookup_key, case_id)
);

CREATE INDEX IF NOT EXISTS idx_citizen_case_links_lookup_key ON citizen_case_links(subject_lookup_key);
CREATE INDEX IF NOT EXISTS idx_citizen_case_links_case_id ON citizen_case_links(case_id);

CREATE TABLE IF NOT EXISTS police_units (
    id UUID PRIMARY KEY,
    code VARCHAR(100) NOT NULL UNIQUE,
    name VARCHAR(255) NOT NULL,
    unit_type VARCHAR(50) NOT NULL,
    unit_level VARCHAR(50) NOT NULL,
    parent_unit_id UUID,
    province_code VARCHAR(50) NOT NULL,
    district_code VARCHAR(50),
    ward_code VARCHAR(50),
    latitude DOUBLE PRECISION,
    longitude DOUBLE PRECISION,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL
);

CREATE TABLE IF NOT EXISTS police_unit_crime_categories (
    unit_id UUID NOT NULL,
    category_id UUID NOT NULL,
    PRIMARY KEY (unit_id, category_id)
);

CREATE INDEX IF NOT EXISTS idx_police_unit_crime_categories_category
    ON police_unit_crime_categories (category_id);

CREATE TABLE IF NOT EXISTS duty_shifts (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL,
    unit_id UUID NOT NULL,
    role_on_duty VARCHAR(50) NOT NULL,
    province_code VARCHAR(50) NOT NULL,
    ward_code VARCHAR(50),
    starts_at TIMESTAMP NOT NULL,
    ends_at TIMESTAMP NOT NULL,
    created_at TIMESTAMP NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_duty_shifts_ward_active
    ON duty_shifts (province_code, ward_code, starts_at, ends_at);
CREATE INDEX IF NOT EXISTS idx_duty_shifts_user_id ON duty_shifts (user_id);
CREATE INDEX IF NOT EXISTS idx_duty_shifts_unit_id ON duty_shifts (unit_id);

CREATE TABLE IF NOT EXISTS case_dispatch_audits (
    id UUID PRIMARY KEY,
    case_id UUID NOT NULL,
    duty_shift_id UUID,
    assigned_officer_id UUID,
    assigned_unit_id UUID,
    reason VARCHAR(100) NOT NULL,
    open_case_count INTEGER,
    created_at TIMESTAMP NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_case_dispatch_audits_case_id ON case_dispatch_audits(case_id);

CREATE TABLE IF NOT EXISTS case_routing_requests (
    id UUID PRIMARY KEY,
    case_id UUID NOT NULL,
    routing_type VARCHAR(50) NOT NULL,
    status VARCHAR(50) NOT NULL,
    from_unit_id UUID NOT NULL,
    to_unit_id UUID NOT NULL,
    initiated_by_user_id UUID NOT NULL,
    reason VARCHAR(2000) NOT NULL,
    case_status_before VARCHAR(50) NOT NULL,
    resolved_by_user_id UUID,
    resolved_at TIMESTAMP,
    resolved_reason VARCHAR(2000),
    created_at TIMESTAMP NOT NULL
);

-- H2 does not support PostgreSQL-style partial unique indexes (WHERE status = 'PENDING').
-- Duplicate pending rows are prevented by application checks + InitiateCaseRoutingRequestHandler conflict mapping.
CREATE INDEX IF NOT EXISTS idx_case_routing_requests_status ON case_routing_requests (status, created_at DESC);

CREATE TABLE IF NOT EXISTS case_events (
    id UUID PRIMARY KEY,
    case_id UUID NOT NULL,
    event_type VARCHAR(50) NOT NULL,
    actor_kind VARCHAR(20) NOT NULL,
    actor_user_id UUID,
    actor_unit_id UUID,
    actor_role VARCHAR(100),
    actor_label VARCHAR(255) NOT NULL,
    source VARCHAR(50) NOT NULL DEFAULT 'SYSTEM',
    severity VARCHAR(30) NOT NULL DEFAULT 'INFO',
    summary VARCHAR(2000) NOT NULL,
    payload VARCHAR(10000),
    previous_state VARCHAR(10000),
    new_state VARCHAR(10000),
    visibility VARCHAR(20) NOT NULL DEFAULT 'INTERNAL',
    is_visible_to_case_team BOOLEAN NOT NULL DEFAULT TRUE,
    published_at TIMESTAMP,
    created_at TIMESTAMP NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_case_events_case_created_at
    ON case_events(case_id, created_at ASC);

-- H2 cannot express Postgres partial unique index (Flyway V13); app enforces one active row via isActiveStaff.
CREATE TABLE IF NOT EXISTS case_assignments (
    id UUID PRIMARY KEY,
    case_id UUID NOT NULL,
    user_id UUID NOT NULL,
    assignment_role VARCHAR(20) NOT NULL,
    added_by_user_id UUID NOT NULL,
    created_at TIMESTAMP NOT NULL,
    removed_at TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_case_assignments_case_user
    ON case_assignments (case_id, user_id);

CREATE INDEX IF NOT EXISTS idx_case_assignments_case_active
    ON case_assignments (case_id);

CREATE TABLE IF NOT EXISTS case_notes (
    id UUID PRIMARY KEY,
    case_id UUID NOT NULL,
    created_by UUID NOT NULL,
    created_at TIMESTAMP NOT NULL
);

CREATE TABLE IF NOT EXISTS case_note_versions (
    id UUID PRIMARY KEY,
    note_id UUID NOT NULL,
    version INT NOT NULL,
    body_html CLOB NOT NULL,
    edited_by UUID NOT NULL,
    edited_at TIMESTAMP NOT NULL,
    UNIQUE (note_id, version)
);

CREATE INDEX IF NOT EXISTS idx_case_notes_case_id ON case_notes(case_id);
CREATE INDEX IF NOT EXISTS idx_case_note_versions_note_id ON case_note_versions(note_id, version DESC);

CREATE TABLE IF NOT EXISTS case_closure_results (
    id UUID PRIMARY KEY,
    case_id UUID NOT NULL,
    closure_sequence INT NOT NULL,
    closure_type VARCHAR(32) NOT NULL,
    description_text CLOB NOT NULL,
    status_at_close VARCHAR(50) NOT NULL,
    file_name VARCHAR(500),
    mime_type VARCHAR(255),
    file_size BIGINT,
    storage_bucket VARCHAR(255),
    storage_key VARCHAR(1000),
    published_by UUID NOT NULL,
    published_at TIMESTAMP NOT NULL,
    superseded_at TIMESTAMP,
    UNIQUE (case_id, closure_sequence)
);

-- Partial unique index (one active closure per case) is in Flyway V18 for PostgreSQL.
-- H2 test schema omits it; uniqueness of active rows is enforced in application code.

CREATE TABLE IF NOT EXISTS case_closure_attachments (
    id UUID PRIMARY KEY,
    case_id UUID NOT NULL,
    uploaded_by UUID NOT NULL,
    file_name VARCHAR(500) NOT NULL,
    mime_type VARCHAR(255) NOT NULL,
    file_size BIGINT NOT NULL,
    storage_bucket VARCHAR(255) NOT NULL,
    storage_key VARCHAR(1000) NOT NULL,
    upload_status VARCHAR(32) NOT NULL,
    upload_expires_at TIMESTAMP,
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_case_closure_attachments_case_id ON case_closure_attachments (case_id);

CREATE TABLE IF NOT EXISTS unit_notifications (
    id UUID PRIMARY KEY,
    unit_id UUID NOT NULL,
    user_id UUID NOT NULL,
    case_id UUID NOT NULL,
    source_event_id UUID NOT NULL,
    notification_type VARCHAR(50) NOT NULL,
    created_at TIMESTAMP NOT NULL,
    UNIQUE (source_event_id, user_id)
);

CREATE INDEX IF NOT EXISTS idx_unit_notifications_user_created ON unit_notifications(user_id, created_at DESC);
