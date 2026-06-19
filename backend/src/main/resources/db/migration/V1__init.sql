CREATE EXTENSION IF NOT EXISTS postgis;
CREATE EXTENSION IF NOT EXISTS pgcrypto;

CREATE TABLE crime_categories (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    code TEXT NOT NULL UNIQUE,
    name TEXT NOT NULL,
    description TEXT,
    default_urgency_level TEXT,
    default_department_type TEXT,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    deleted_at TIMESTAMPTZ
);

CREATE TABLE reporter_identities (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    encrypted_full_name BYTEA,
    encrypted_phone_number BYTEA,
    encrypted_email BYTEA,
    encrypted_address BYTEA,
    is_anonymous BOOLEAN NOT NULL DEFAULT TRUE,
    encryption_key_id TEXT NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE roles (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    code TEXT NOT NULL UNIQUE,
    name TEXT NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE permissions (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    code TEXT NOT NULL UNIQUE,
    description TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE role_permissions (
    role_id UUID NOT NULL REFERENCES roles(id) ON DELETE CASCADE,
    permission_id UUID NOT NULL REFERENCES permissions(id) ON DELETE CASCADE,
    PRIMARY KEY (role_id, permission_id)
);

CREATE INDEX idx_role_permissions_permission_id ON role_permissions(permission_id);

CREATE TABLE users (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    username TEXT NOT NULL UNIQUE,
    email TEXT UNIQUE,
    password_hash TEXT NOT NULL,
    account_type TEXT NOT NULL,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_users_account_type ON users(account_type);

CREATE TABLE user_roles (
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    role_id UUID NOT NULL REFERENCES roles(id) ON DELETE CASCADE,
    assigned_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (user_id, role_id)
);

CREATE TABLE police_units (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    code TEXT NOT NULL UNIQUE,
    name TEXT NOT NULL,
    unit_type TEXT NOT NULL,
    province_code TEXT NOT NULL,
    district_code TEXT,
    ward_code TEXT,
    address_text TEXT,
    location GEOGRAPHY(Point, 4326) NOT NULL,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_police_units_location ON police_units USING GIST (location);

CREATE TABLE officer_jurisdictions (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    scope_level TEXT NOT NULL,
    province_code TEXT,
    district_code TEXT,
    ward_code TEXT,
    unit_id UUID REFERENCES police_units(id),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_officer_jurisdictions_user_id ON officer_jurisdictions(user_id);

CREATE TABLE report_cases (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    case_code TEXT NOT NULL UNIQUE,
    citizen_user_id UUID NOT NULL REFERENCES users(id),
    category_id UUID NOT NULL REFERENCES crime_categories(id),
    description TEXT NOT NULL,
    occurred_at TIMESTAMPTZ,
    reported_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    status TEXT NOT NULL,
    has_weapon BOOLEAN NOT NULL DEFAULT FALSE,
    is_happening_now BOOLEAN NOT NULL DEFAULT FALSE,
    has_injured_people BOOLEAN NOT NULL DEFAULT FALSE,
    urgency_score INTEGER,
    urgency_level TEXT,
    urgency_status TEXT,
    province_code TEXT,
    district_code TEXT,
    ward_code TEXT,
    address_text TEXT,
    incident_location GEOGRAPHY(Point, 4326) NOT NULL,
    reporter_identity_id UUID REFERENCES reporter_identities(id),
    assigned_unit_id UUID,
    assigned_officer_id UUID,
    version INTEGER NOT NULL DEFAULT 1,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    deleted_at TIMESTAMPTZ
);

CREATE INDEX idx_report_cases_citizen_user_id ON report_cases(citizen_user_id);
CREATE INDEX idx_report_cases_incident_location ON report_cases USING GIST (incident_location);
CREATE INDEX idx_report_cases_status_created_at ON report_cases(status, created_at DESC);
CREATE INDEX idx_report_cases_district_status_created_at ON report_cases(district_code, status, created_at DESC);
CREATE INDEX idx_report_cases_urgency_status_created_at ON report_cases(urgency_level, status, created_at DESC);
CREATE INDEX idx_report_cases_assigned_unit_status ON report_cases(assigned_unit_id, status);

ALTER TABLE report_cases
    ADD CONSTRAINT fk_report_cases_assigned_unit
    FOREIGN KEY (assigned_unit_id) REFERENCES police_units(id);

CREATE TABLE evidence_files (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    case_id UUID NOT NULL REFERENCES report_cases(id),
    file_name TEXT NOT NULL,
    file_type TEXT NOT NULL,
    mime_type TEXT NOT NULL,
    file_size BIGINT NOT NULL,
    storage_bucket TEXT NOT NULL,
    storage_key TEXT NOT NULL,
    checksum TEXT,
    upload_status TEXT NOT NULL DEFAULT 'PendingUpload',
    upload_expires_at TIMESTAMPTZ,
    confirmed_at TIMESTAMPTZ,
    last_reconciled_at TIMESTAMPTZ,
    uploaded_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_evidence_files_case_id ON evidence_files(case_id);
CREATE INDEX idx_evidence_files_upload_status_expires ON evidence_files(upload_status, upload_expires_at);

CREATE TABLE case_status_histories (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    case_id UUID NOT NULL REFERENCES report_cases(id),
    from_status TEXT,
    to_status TEXT NOT NULL,
    reason TEXT,
    note TEXT,
    changed_by UUID,
    changed_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_case_status_histories_case_changed_at ON case_status_histories(case_id, changed_at DESC);

CREATE TABLE unit_shifts (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    unit_id UUID NOT NULL REFERENCES police_units(id),
    starts_at TIMESTAMPTZ NOT NULL,
    ends_at TIMESTAMPTZ NOT NULL,
    status TEXT NOT NULL,
    current_load INTEGER NOT NULL DEFAULT 0,
    max_capacity INTEGER NOT NULL DEFAULT 5
);

CREATE INDEX idx_unit_shifts_unit_status_time ON unit_shifts(unit_id, status, starts_at, ends_at);
CREATE INDEX idx_unit_shifts_status_time_capacity ON unit_shifts(status, starts_at, ends_at, current_load);
