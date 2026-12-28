-- Test and local demo commanders for ward, province, and national scope.
-- V4 seeds commander.demo at province scope only. Integration tests also log in as
-- commander.ward.demo, commander.province.demo, and commander.national.demo.

INSERT INTO users (id, username, email, password_hash, account_type, is_active, created_at, updated_at) VALUES
    ('b0000001-0000-4000-8000-000000000021', 'commander.ward.demo', 'commander.ward@demo.local',
     '$2a$10$JIhNM2sr0iSaIoSl93Dic.mJZyvkRYoEp5.tqz73aI5l77FD3W.d6', 'internal', TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    ('b0000001-0000-4000-8000-000000000022', 'commander.province.demo', 'commander.province@demo.local',
     '$2a$10$JIhNM2sr0iSaIoSl93Dic.mJZyvkRYoEp5.tqz73aI5l77FD3W.d6', 'internal', TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    ('b0000001-0000-4000-8000-000000000023', 'commander.national.demo', 'commander.national@demo.local',
     '$2a$10$JIhNM2sr0iSaIoSl93Dic.mJZyvkRYoEp5.tqz73aI5l77FD3W.d6', 'internal', TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);

INSERT INTO user_roles (user_id, role_id) VALUES
    ('b0000001-0000-4000-8000-000000000021', 'a0000001-0000-4000-8000-000000000005'),
    ('b0000001-0000-4000-8000-000000000022', 'a0000001-0000-4000-8000-000000000005'),
    ('b0000001-0000-4000-8000-000000000023', 'a0000001-0000-4000-8000-000000000005');

INSERT INTO officer_jurisdictions (id, user_id, scope_level, province_code, ward_code, unit_id, created_at) VALUES
    ('c0000001-0000-4000-8000-000000000031', 'b0000001-0000-4000-8000-000000000021',
     'WARD', '12', '7948', 'f0000001-0000-4000-8000-000000000001', CURRENT_TIMESTAMP),
    ('c0000001-0000-4000-8000-000000000032', 'b0000001-0000-4000-8000-000000000022',
     'PROVINCE', '12', NULL, 'f0000001-0000-4000-8000-000000000002', CURRENT_TIMESTAMP),
    ('c0000001-0000-4000-8000-000000000033', 'b0000001-0000-4000-8000-000000000023',
     'ALL', NULL, NULL, NULL, CURRENT_TIMESTAMP);
