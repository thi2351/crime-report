-- Extend demo duty shifts through 2028 and align dispatcher permissions with read-only routing.

UPDATE duty_shifts
SET ends_at = TIMESTAMPTZ '2028-01-01 00:00:00+00'
WHERE id::text LIKE 'e0000001-0000-4000-8000-%'
  AND ends_at = TIMESTAMPTZ '2027-01-01 00:00:00+00';

DELETE FROM role_permissions
WHERE role_id = 'a0000001-0000-4000-8000-000000000004'
  AND permission_id = 'd0000001-0000-4000-8000-000000000005';

INSERT INTO role_permissions (role_id, permission_id) VALUES
    ('a0000001-0000-4000-8000-000000000004', 'd0000001-0000-4000-8000-000000000011');

INSERT INTO users (id, username, email, password_hash, account_type, is_active, created_at, updated_at) VALUES
    ('b0000001-0000-4000-8000-000000000024', 'dispatcher.demo', 'dispatcher@demo.local',
     '$2a$10$JIhNM2sr0iSaIoSl93Dic.mJZyvkRYoEp5.tqz73aI5l77FD3W.d6', 'internal', TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);

INSERT INTO user_roles (user_id, role_id) VALUES
    ('b0000001-0000-4000-8000-000000000024', 'a0000001-0000-4000-8000-000000000004');

INSERT INTO officer_jurisdictions (id, user_id, scope_level, province_code, ward_code, unit_id, created_at) VALUES
    ('c0000001-0000-4000-8000-000000000024', 'b0000001-0000-4000-8000-000000000024',
     'WARD', '12', '7948', 'f0000001-0000-4000-8000-000000000001', CURRENT_TIMESTAMP);
