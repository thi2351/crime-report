-- Demo seed (PostgreSQL). bcrypt hashes only — see LOCAL-DEV.md.


-- Demo users (bcrypt hashes — local dev only; see LOCAL-DEV.md)
INSERT INTO users (id, username, email, password_hash, account_type, is_active, created_at, updated_at) VALUES
    ('b0000001-0000-4000-8000-000000000001', 'citizen.demo', 'citizen@demo.local',
     '$2a$10$JIhNM2sr0iSaIoSl93Dic.mJZyvkRYoEp5.tqz73aI5l77FD3W.d6', 'citizen', TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    ('b0000001-0000-4000-8000-000000000002', 'officer.demo', 'officer@demo.local',
     '$2a$10$JIhNM2sr0iSaIoSl93Dic.mJZyvkRYoEp5.tqz73aI5l77FD3W.d6', 'internal', TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);

INSERT INTO user_roles (user_id, role_id) VALUES
    ('b0000001-0000-4000-8000-000000000001', 'a0000001-0000-4000-8000-000000000001'),
    ('b0000001-0000-4000-8000-000000000002', 'a0000001-0000-4000-8000-000000000002');

INSERT INTO officer_jurisdictions (id, user_id, scope_level, province_code, ward_code, created_at) VALUES
    ('c0000001-0000-4000-8000-000000000001', 'b0000001-0000-4000-8000-000000000002',
     'WARD', '12', '7948', CURRENT_TIMESTAMP);

-- Police units (PostGIS)
INSERT INTO police_units (id, code, name, unit_type, province_code, ward_code, location, is_active, created_at, updated_at) VALUES
    ('f0000001-0000-4000-8000-000000000001', 'UNIT-W7948', 'CAP Phường Bến Thành', 'WARD_POLICE',
     '12', '7948', ST_SetSRID(ST_MakePoint(106.6979, 10.7720), 4326)::geography, TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    ('f0000001-0000-4000-8000-000000000002', 'UNIT-P12', 'CATP TP.HCM', 'PROVINCIAL_POLICE',
     '12', NULL, ST_SetSRID(ST_MakePoint(106.6600, 10.7769), 4326)::geography, TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);

-- Link existing officer.demo jurisdiction to ward unit
UPDATE officer_jurisdictions
SET unit_id = 'f0000001-0000-4000-8000-000000000001'
WHERE id = 'c0000001-0000-4000-8000-000000000001';

-- Extended demo users (bcrypt hashes — local dev only; see LOCAL-DEV.md)
-- Final seeded set for local testing:
-- - Citizens: citizen.demo (V2), citizen.demo2, citizen.demo3
-- - Duty officers: officer.demo (V2), officer.demo2
-- - Investigators: investigator.demo, investigator.demo2
-- - Commander: commander.demo
-- - Admin: admin.demo
INSERT INTO users (id, username, email, password_hash, account_type, is_active, created_at, updated_at) VALUES
    ('b0000001-0000-4000-8000-000000000003', 'investigator.demo', 'investigator@demo.local',
     '$2a$10$JIhNM2sr0iSaIoSl93Dic.mJZyvkRYoEp5.tqz73aI5l77FD3W.d6', 'internal', TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    ('b0000001-0000-4000-8000-000000000004', 'investigator.demo2', 'investigator2@demo.local',
     '$2a$10$JIhNM2sr0iSaIoSl93Dic.mJZyvkRYoEp5.tqz73aI5l77FD3W.d6', 'internal', TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    ('b0000001-0000-4000-8000-000000000005', 'officer.demo2', 'officer2@demo.local',
     '$2a$10$JIhNM2sr0iSaIoSl93Dic.mJZyvkRYoEp5.tqz73aI5l77FD3W.d6', 'internal', TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    ('b0000001-0000-4000-8000-000000000006', 'commander.demo', 'commander@demo.local',
     '$2a$10$JIhNM2sr0iSaIoSl93Dic.mJZyvkRYoEp5.tqz73aI5l77FD3W.d6', 'internal', TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    ('b0000001-0000-4000-8000-000000000007', 'admin.demo', 'admin@demo.local',
     '$2a$10$JIhNM2sr0iSaIoSl93Dic.mJZyvkRYoEp5.tqz73aI5l77FD3W.d6', 'internal', TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    ('b0000001-0000-4000-8000-000000000008', 'citizen.demo2', 'citizen2@demo.local',
     '$2a$10$JIhNM2sr0iSaIoSl93Dic.mJZyvkRYoEp5.tqz73aI5l77FD3W.d6', 'citizen', TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    ('b0000001-0000-4000-8000-000000000009', 'citizen.demo3', 'citizen3@demo.local',
     '$2a$10$JIhNM2sr0iSaIoSl93Dic.mJZyvkRYoEp5.tqz73aI5l77FD3W.d6', 'citizen', TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);

-- Role assignments
INSERT INTO user_roles (user_id, role_id) VALUES
    ('b0000001-0000-4000-8000-000000000003', 'a0000001-0000-4000-8000-000000000003'),
    ('b0000001-0000-4000-8000-000000000004', 'a0000001-0000-4000-8000-000000000003'),
    ('b0000001-0000-4000-8000-000000000005', 'a0000001-0000-4000-8000-000000000002'),
    ('b0000001-0000-4000-8000-000000000006', 'a0000001-0000-4000-8000-000000000005'),
    ('b0000001-0000-4000-8000-000000000007', 'a0000001-0000-4000-8000-000000000006'),
    ('b0000001-0000-4000-8000-000000000008', 'a0000001-0000-4000-8000-000000000001'),
    ('b0000001-0000-4000-8000-000000000009', 'a0000001-0000-4000-8000-000000000001');

-- Jurisdictions for new demo users
INSERT INTO officer_jurisdictions (id, user_id, scope_level, province_code, ward_code, unit_id, created_at) VALUES
    ('c0000001-0000-4000-8000-000000000002', 'b0000001-0000-4000-8000-000000000003',
     'WARD', '12', '7948', 'f0000001-0000-4000-8000-000000000001', CURRENT_TIMESTAMP),
    ('c0000001-0000-4000-8000-000000000003', 'b0000001-0000-4000-8000-000000000004',
     'WARD', '12', '7948', 'f0000001-0000-4000-8000-000000000001', CURRENT_TIMESTAMP),
    ('c0000001-0000-4000-8000-000000000004', 'b0000001-0000-4000-8000-000000000005',
     'WARD', '12', '7948', 'f0000001-0000-4000-8000-000000000001', CURRENT_TIMESTAMP),
    ('c0000001-0000-4000-8000-000000000005', 'b0000001-0000-4000-8000-000000000006',
     'PROVINCE', '12', NULL, 'f0000001-0000-4000-8000-000000000002', CURRENT_TIMESTAMP);


UPDATE users
SET full_name = 'Nguyễn Văn Demo',
    phone_number = '0901234567',
    address = '123 Đường Demo, Q.Bình Thạnh, TP.HCM'
WHERE username = 'citizen.demo';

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

-- Demo: Ben Thanh (7948) investigator roster — one on-duty shift per crime-category desk (10.5 auto-staff / load-balance)
-- investigator.demo (CYBER) already seeded in V12; investigator.demo2 (SOCIAL_ORDER) in V4; this adds demo3–demo4.

INSERT INTO users (id, username, email, password_hash, account_type, is_active, created_at, updated_at) VALUES
    ('b0000001-0000-4000-8000-000000000012', 'investigator.demo3', 'investigator3@demo.local',
     '$2a$10$JIhNM2sr0iSaIoSl93Dic.mJZyvkRYoEp5.tqz73aI5l77FD3W.d6', 'internal', TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    ('b0000001-0000-4000-8000-000000000013', 'investigator.demo4', 'investigator4@demo.local',
     '$2a$10$JIhNM2sr0iSaIoSl93Dic.mJZyvkRYoEp5.tqz73aI5l77FD3W.d6', 'internal', TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);

INSERT INTO user_roles (user_id, role_id) VALUES
    ('b0000001-0000-4000-8000-000000000012', 'a0000001-0000-4000-8000-000000000003'),
    ('b0000001-0000-4000-8000-000000000013', 'a0000001-0000-4000-8000-000000000003');

INSERT INTO officer_jurisdictions (id, user_id, scope_level, province_code, ward_code, unit_id, created_at) VALUES
    ('c0000001-0000-4000-8000-000000000012', 'b0000001-0000-4000-8000-000000000012',
     'WARD', '12', '7948', 'f0000001-0000-4000-8000-000000000001', CURRENT_TIMESTAMP),
    ('c0000001-0000-4000-8000-000000000013', 'b0000001-0000-4000-8000-000000000013',
     'WARD', '12', '7948', 'f0000001-0000-4000-8000-000000000001', CURRENT_TIMESTAMP);

INSERT INTO duty_shifts (
    id, user_id, unit_id, role_on_duty, province_code, ward_code,
    starts_at, ends_at, desk_type, created_at
) VALUES
    ('e0000001-0000-4000-8000-000000000005',
     'b0000001-0000-4000-8000-000000000004',
     'f0000001-0000-4000-8000-000000000001',
     'INVESTIGATOR', '12', '7948',
     TIMESTAMPTZ '2026-01-01 00:00:00+00', TIMESTAMPTZ '2027-01-01 00:00:00+00',
     'SOCIAL_ORDER', CURRENT_TIMESTAMP),
    ('e0000001-0000-4000-8000-000000000006',
     'b0000001-0000-4000-8000-000000000012',
     'f0000001-0000-4000-8000-000000000001',
     'INVESTIGATOR', '12', '7948',
     TIMESTAMPTZ '2026-01-01 00:00:00+00', TIMESTAMPTZ '2027-01-01 00:00:00+00',
     'DRUGS', CURRENT_TIMESTAMP),
    ('e0000001-0000-4000-8000-000000000007',
     'b0000001-0000-4000-8000-000000000013',
     'f0000001-0000-4000-8000-000000000001',
     'INVESTIGATOR', '12', '7948',
     TIMESTAMPTZ '2026-01-01 00:00:00+00', TIMESTAMPTZ '2027-01-01 00:00:00+00',
     'ECONOMIC', CURRENT_TIMESTAMP);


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
