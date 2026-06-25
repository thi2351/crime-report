-- Story 8.1: Emergency Dispatch Matrix — duty_shifts table + demo seed
-- unit_shifts (V1) is deprecated for dispatch; Epic 8 uses per-officer duty_shifts.
-- On-duty eligibility = shift window only (no officer availability toggle).
-- End duty is automatic: when now() >= ends_at the row is excluded by dispatch queries (no clock-out).

CREATE TABLE duty_shifts (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id         UUID NOT NULL REFERENCES users(id),
    unit_id         UUID NOT NULL REFERENCES police_units(id),
    role_on_duty    TEXT NOT NULL CHECK (role_on_duty IN ('DUTY_OFFICER', 'INVESTIGATOR')),
    province_code   TEXT NOT NULL,
    ward_code       TEXT,
    starts_at       TIMESTAMPTZ NOT NULL,
    ends_at         TIMESTAMPTZ NOT NULL,
    desk_type       TEXT,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT duty_shifts_time_range CHECK (ends_at > starts_at)
);

CREATE INDEX idx_duty_shifts_ward_active
    ON duty_shifts (province_code, ward_code, starts_at, ends_at);
CREATE INDEX idx_duty_shifts_user_id ON duty_shifts (user_id);
CREATE INDEX idx_duty_shifts_unit_id ON duty_shifts (unit_id);

COMMENT ON TABLE unit_shifts IS 'Deprecated for Epic 8 dispatch — use duty_shifts for Ma trận Địa bàn & Trực ban';

-- Additional ward police units (V4 has UNIT-W7948 + UNIT-P12 provincial)
INSERT INTO police_units (id, code, name, unit_type, province_code, ward_code, location, is_active, created_at, updated_at) VALUES
    ('f0000001-0000-4000-8000-000000000003', 'UNIT-W2572', 'CAP Phường Bàn Cờ', 'WARD_POLICE',
     '12', '2572', ST_SetSRID(ST_MakePoint(106.6880, 10.7750), 4326)::geography, TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    ('f0000001-0000-4000-8000-000000000004', 'UNIT-W7692', 'CAP Phường Sài Gòn', 'WARD_POLICE',
     '12', '7692', ST_SetSRID(ST_MakePoint(106.6950, 10.7780), 4326)::geography, TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);

-- Demo duty shifts: fixed 1-year window (2026-01-01 → 2027-01-01 UTC)
INSERT INTO duty_shifts (
    id, user_id, unit_id, role_on_duty, province_code, ward_code,
    starts_at, ends_at, desk_type, created_at
) VALUES
    ('e0000001-0000-4000-8000-000000000001',
     'b0000001-0000-4000-8000-000000000002',
     'f0000001-0000-4000-8000-000000000001',
     'DUTY_OFFICER', '12', '7948',
     TIMESTAMPTZ '2026-01-01 00:00:00+00', TIMESTAMPTZ '2027-01-01 00:00:00+00',
     'GENERAL', CURRENT_TIMESTAMP),
    ('e0000001-0000-4000-8000-000000000002',
     'b0000001-0000-4000-8000-000000000005',
     'f0000001-0000-4000-8000-000000000001',
     'DUTY_OFFICER', '12', '7948',
     TIMESTAMPTZ '2026-01-01 00:00:00+00', TIMESTAMPTZ '2027-01-01 00:00:00+00',
     'GENERAL', CURRENT_TIMESTAMP),
    ('e0000001-0000-4000-8000-000000000003',
     'b0000001-0000-4000-8000-000000000003',
     'f0000001-0000-4000-8000-000000000001',
     'INVESTIGATOR', '12', '7948',
     TIMESTAMPTZ '2026-01-01 00:00:00+00', TIMESTAMPTZ '2027-01-01 00:00:00+00',
     'CYBER', CURRENT_TIMESTAMP),
    ('e0000001-0000-4000-8000-000000000004',
     'b0000001-0000-4000-8000-000000000006',
     'f0000001-0000-4000-8000-000000000002',
     'DUTY_OFFICER', '12', NULL,
     TIMESTAMPTZ '2026-01-01 00:00:00+00', TIMESTAMPTZ '2027-01-01 00:00:00+00',
     'PROVINCIAL', CURRENT_TIMESTAMP);
