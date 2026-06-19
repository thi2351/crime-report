-- Story 3.2: Decrypt Audit Log (FR-19, NFR-2, NFR-11).
-- Every reporter-identity decrypt attempt (success or authorization failure) is recorded here.

CREATE TABLE reporter_identity_access_log (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    case_id UUID NOT NULL REFERENCES report_cases(id),
    reporter_identity_id UUID REFERENCES reporter_identities(id),
    actor_user_id UUID NOT NULL REFERENCES users(id),
    outcome TEXT NOT NULL CHECK (outcome IN ('SUCCESS', 'DENIED')),
    reason TEXT,
    client_ip TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_reporter_identity_access_log_case_id ON reporter_identity_access_log(case_id);
CREATE INDEX idx_reporter_identity_access_log_actor ON reporter_identity_access_log(actor_user_id);

-- New permission: authorized, audited decrypt of reporter identity.
INSERT INTO permissions (id, code, description, created_at) VALUES
    ('d0000001-0000-4000-8000-00000000000d', 'reporter_identity:decrypt', 'Authorized decrypt of reporter identity (audited)', now());

-- Granted to INVESTIGATOR (assigned investigator contacts the reporter) and COMMANDER (oversight).
INSERT INTO role_permissions (role_id, permission_id) VALUES
    ('a0000001-0000-4000-8000-000000000003', 'd0000001-0000-4000-8000-00000000000d'),
    ('a0000001-0000-4000-8000-000000000005', 'd0000001-0000-4000-8000-00000000000d');
