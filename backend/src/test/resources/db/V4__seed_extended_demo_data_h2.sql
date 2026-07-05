-- Police units (H2-compatible — no PostGIS)
INSERT INTO police_units (id, code, name, unit_type, unit_level, parent_unit_id, province_code, ward_code, latitude, longitude, is_active, created_at, updated_at) VALUES
    ('f0000001-0000-4000-8000-000000000001', 'UNIT-W7948', 'CAP Phường Bến Thành', 'GENERAL_POLICE', 'WARD', NULL,
     '12', '7948', 10.7720, 106.6979, TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    ('f0000001-0000-4000-8000-000000000002', 'UNIT-P12', 'CATP TP.HCM', 'GENERAL_POLICE', 'PROVINCE', NULL,
     '12', NULL, 10.7769, 106.6600, TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);

-- Link existing officer.demo jurisdiction to ward unit
UPDATE officer_jurisdictions
SET unit_id = 'f0000001-0000-4000-8000-000000000001'
WHERE id = 'c0000001-0000-4000-8000-000000000001';

-- Extended demo users (bcrypt hashes — test fixtures only)
INSERT INTO users (id, username, email, password_hash, account_type, is_active, created_at, updated_at) VALUES
    ('b0000001-0000-4000-8000-000000000003', 'investigator.demo', 'investigator@demo.local',
     '$2a$10$JIhNM2sr0iSaIoSl93Dic.mJZyvkRYoEp5.tqz73aI5l77FD3W.d6', 'internal', TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    ('b0000001-0000-4000-8000-000000000004', 'commander.ward.demo', 'commander.ward@demo.local',
     '$2a$10$JIhNM2sr0iSaIoSl93Dic.mJZyvkRYoEp5.tqz73aI5l77FD3W.d6', 'internal', TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    ('b0000001-0000-4000-8000-000000000005', 'commander.province.demo', 'commander.province@demo.local',
     '$2a$10$JIhNM2sr0iSaIoSl93Dic.mJZyvkRYoEp5.tqz73aI5l77FD3W.d6', 'internal', TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    ('b0000001-0000-4000-8000-000000000006', 'commander.national.demo', 'commander.national@demo.local',
     '$2a$10$JIhNM2sr0iSaIoSl93Dic.mJZyvkRYoEp5.tqz73aI5l77FD3W.d6', 'internal', TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);

-- Role assignments
INSERT INTO user_roles (user_id, role_id) VALUES
    ('b0000001-0000-4000-8000-000000000003', 'a0000001-0000-4000-8000-000000000003'),
    ('b0000001-0000-4000-8000-000000000004', 'a0000001-0000-4000-8000-000000000005'),
    ('b0000001-0000-4000-8000-000000000005', 'a0000001-0000-4000-8000-000000000005'),
    ('b0000001-0000-4000-8000-000000000006', 'a0000001-0000-4000-8000-000000000005');

-- Jurisdictions for new demo users
INSERT INTO officer_jurisdictions (id, user_id, scope_level, province_code, ward_code, unit_id, created_at) VALUES
    ('c0000001-0000-4000-8000-000000000002', 'b0000001-0000-4000-8000-000000000003',
     'WARD', '12', '7948', 'f0000001-0000-4000-8000-000000000001', CURRENT_TIMESTAMP),
    ('c0000001-0000-4000-8000-000000000003', 'b0000001-0000-4000-8000-000000000004',
     'WARD', '12', '7948', 'f0000001-0000-4000-8000-000000000001', CURRENT_TIMESTAMP),
    ('c0000001-0000-4000-8000-000000000004', 'b0000001-0000-4000-8000-000000000005',
     'PROVINCE', '12', NULL, 'f0000001-0000-4000-8000-000000000002', CURRENT_TIMESTAMP),
    ('c0000001-0000-4000-8000-000000000005', 'b0000001-0000-4000-8000-000000000006',
     'ALL', NULL, NULL, NULL, CURRENT_TIMESTAMP);
