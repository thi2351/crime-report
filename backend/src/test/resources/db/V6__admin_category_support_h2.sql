INSERT INTO permissions (id, code, description, created_at) VALUES
    ('d0000001-0000-4000-8000-00000000000c', 'crime_category:manage', 'Admin CRUD crime categories', CURRENT_TIMESTAMP);

INSERT INTO role_permissions (role_id, permission_id) VALUES
    ('a0000001-0000-4000-8000-000000000006', 'd0000001-0000-4000-8000-00000000000c');

INSERT INTO users (id, username, email, password_hash, account_type, is_active, created_at, updated_at) VALUES
    ('b0000001-0000-4000-8000-000000000007', 'admin.demo', 'admin@demo.local',
     '$2a$10$JIhNM2sr0iSaIoSl93Dic.mJZyvkRYoEp5.tqz73aI5l77FD3W.d6', 'internal', TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);

INSERT INTO user_roles (user_id, role_id) VALUES
    ('b0000001-0000-4000-8000-000000000007', 'a0000001-0000-4000-8000-000000000006');
