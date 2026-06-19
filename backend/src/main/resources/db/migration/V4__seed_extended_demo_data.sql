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
