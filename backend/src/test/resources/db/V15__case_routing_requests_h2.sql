-- Story 10.12 H2 mirror: ward 524 demo officer for routing tests

INSERT INTO police_units (id, code, name, unit_type, unit_level, parent_unit_id, province_code, ward_code, latitude, longitude, is_active, created_at, updated_at) VALUES
    ('f0000001-0000-4000-8000-000000000005', 'UNIT-W524', 'CAP Phường Xóm Chiếu', 'GENERAL_POLICE', 'WARD', NULL,
     '12', '524', 10.7620, 106.7050, TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);

INSERT INTO users (id, username, email, password_hash, account_type, is_active, created_at, updated_at) VALUES
    ('b0000001-0000-4000-8000-00000000000a', 'officer.ward524', 'officer524@demo.local',
     '$2a$10$JIhNM2sr0iSaIoSl93Dic.mJZyvkRYoEp5.tqz73aI5l77FD3W.d6', 'internal', TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);

INSERT INTO user_roles (user_id, role_id) VALUES
    ('b0000001-0000-4000-8000-00000000000a', 'a0000001-0000-4000-8000-000000000002');

INSERT INTO officer_jurisdictions (id, user_id, scope_level, province_code, ward_code, unit_id, created_at) VALUES
    ('c0000001-0000-4000-8000-000000000008', 'b0000001-0000-4000-8000-00000000000a',
     'WARD', '12', '524', 'f0000001-0000-4000-8000-000000000005', CURRENT_TIMESTAMP);
