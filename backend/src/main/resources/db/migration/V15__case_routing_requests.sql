-- Story 10.12: Duty officer reroute with target acceptance (unit-to-unit)

CREATE TABLE case_routing_requests (
    id                      UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    case_id                 UUID NOT NULL REFERENCES report_cases(id),
    routing_type            TEXT NOT NULL CHECK (routing_type IN ('TRANSFER', 'ESCALATE')),
    status                  TEXT NOT NULL CHECK (status IN ('PENDING', 'ACCEPTED', 'REJECTED')),
    from_unit_id            UUID NOT NULL REFERENCES police_units(id),
    to_unit_id              UUID NOT NULL REFERENCES police_units(id),
    initiated_by_user_id    UUID NOT NULL REFERENCES users(id),
    reason                  TEXT NOT NULL,
    resolved_by_user_id     UUID REFERENCES users(id),
    resolved_at             TIMESTAMPTZ,
    created_at              TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE UNIQUE INDEX uq_case_routing_pending ON case_routing_requests (case_id) WHERE status = 'PENDING';
CREATE INDEX idx_case_routing_requests_status ON case_routing_requests (status, created_at DESC);
CREATE INDEX idx_case_routing_requests_case_id ON case_routing_requests (case_id);
CREATE INDEX idx_case_routing_requests_to_unit ON case_routing_requests (to_unit_id, status);

-- Demo: ward 524 unit + officer for unit-transfer acceptance flows
INSERT INTO police_units (id, code, name, unit_type, province_code, ward_code, location, is_active, created_at, updated_at) VALUES
    ('f0000001-0000-4000-8000-000000000005', 'UNIT-W524', 'CAP Phường Xóm Chiếu', 'WARD_POLICE',
     '12', '524', ST_SetSRID(ST_MakePoint(106.7050, 10.7620), 4326)::geography, TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);

INSERT INTO users (id, username, email, password_hash, account_type, is_active, created_at, updated_at) VALUES
    ('b0000001-0000-4000-8000-00000000000a', 'officer.ward524', 'officer524@demo.local',
     '$2a$10$JIhNM2sr0iSaIoSl93Dic.mJZyvkRYoEp5.tqz73aI5l77FD3W.d6', 'internal', TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);

INSERT INTO user_roles (user_id, role_id) VALUES
    ('b0000001-0000-4000-8000-00000000000a', 'a0000001-0000-4000-8000-000000000002');

INSERT INTO officer_jurisdictions (id, user_id, scope_level, province_code, ward_code, unit_id, created_at) VALUES
    ('c0000001-0000-4000-8000-000000000008', 'b0000001-0000-4000-8000-00000000000a',
     'WARD', '12', '524', 'f0000001-0000-4000-8000-000000000005', CURRENT_TIMESTAMP);

INSERT INTO duty_shifts (
    id, user_id, unit_id, role_on_duty, province_code, ward_code,
    starts_at, ends_at, desk_type, created_at
) VALUES
    ('e0000001-0000-4000-8000-000000000008',
     'b0000001-0000-4000-8000-00000000000a',
     'f0000001-0000-4000-8000-000000000005',
     'DUTY_OFFICER', '12', '524',
     TIMESTAMPTZ '2026-01-01 00:00:00+00', TIMESTAMPTZ '2027-01-01 00:00:00+00',
     'GENERAL', CURRENT_TIMESTAMP);
