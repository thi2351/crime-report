-- Story 8.1 H2 mirror: extra ward units + duty_shifts + officer.demo2 (fixes H2 V4 drift)

INSERT INTO police_units (id, code, name, unit_type, unit_level, parent_unit_id, province_code, ward_code, latitude, longitude, is_active, created_at, updated_at) VALUES
    ('f0000001-0000-4000-8000-000000000003', 'UNIT-W2572', 'CAP Phường Bàn Cờ', 'GENERAL_POLICE', 'WARD', NULL,
     '12', '2572', 10.7750, 106.6880, TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    ('f0000001-0000-4000-8000-000000000004', 'UNIT-W7692', 'CAP Phường Sài Gòn', 'GENERAL_POLICE', 'WARD', NULL,
     '12', '7692', 10.7780, 106.6950, TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);

-- officer.demo2 + jurisdictions (PostgreSQL V4 uses b005; H2 V4 uses b005 for commander.province.demo)
INSERT INTO users (id, username, email, password_hash, account_type, is_active, created_at, updated_at) VALUES
    ('b0000001-0000-4000-8000-000000000008', 'officer.demo2', 'officer2@demo.local',
     '$2a$10$JIhNM2sr0iSaIoSl93Dic.mJZyvkRYoEp5.tqz73aI5l77FD3W.d6', 'internal', TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);

INSERT INTO user_roles (user_id, role_id) VALUES
    ('b0000001-0000-4000-8000-000000000008', 'a0000001-0000-4000-8000-000000000002');

INSERT INTO officer_jurisdictions (id, user_id, scope_level, province_code, ward_code, unit_id, created_at) VALUES
    ('c0000001-0000-4000-8000-000000000006', 'b0000001-0000-4000-8000-000000000008',
     'WARD', '12', '7948', 'f0000001-0000-4000-8000-000000000001', CURRENT_TIMESTAMP);

INSERT INTO duty_shifts (
    id, user_id, unit_id, role_on_duty, province_code, ward_code,
    starts_at, ends_at, created_at
) VALUES
    ('e0000001-0000-4000-8000-000000000001',
     'b0000001-0000-4000-8000-000000000002',
     'f0000001-0000-4000-8000-000000000001',
     'DUTY_OFFICER', '12', '7948',
     TIMESTAMP WITH TIME ZONE '2026-01-01 00:00:00+00', TIMESTAMP WITH TIME ZONE '2027-01-01 00:00:00+00', CURRENT_TIMESTAMP),
    ('e0000001-0000-4000-8000-000000000002',
     'b0000001-0000-4000-8000-000000000008',
     'f0000001-0000-4000-8000-000000000001',
     'DUTY_OFFICER', '12', '7948',
     TIMESTAMP WITH TIME ZONE '2026-01-01 00:00:00+00', TIMESTAMP WITH TIME ZONE '2027-01-01 00:00:00+00', CURRENT_TIMESTAMP),
    ('e0000001-0000-4000-8000-000000000003',
     'b0000001-0000-4000-8000-000000000003',
     'f0000001-0000-4000-8000-000000000001',
     'INVESTIGATOR', '12', '7948',
     TIMESTAMP WITH TIME ZONE '2026-01-01 00:00:00+00', TIMESTAMP WITH TIME ZONE '2027-01-01 00:00:00+00', CURRENT_TIMESTAMP);
