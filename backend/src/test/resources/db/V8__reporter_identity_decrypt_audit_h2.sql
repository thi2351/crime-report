-- Story 3.2 (H2 test seed): grant the decrypt permission so integration tests authenticate
-- with `reporter_identity:decrypt`. The reporter_identity_access_log table itself is created
-- by Hibernate (ddl-auto=create-drop) from ReporterIdentityAccessLogEntity, so only the
-- permission + role grants are needed here.

INSERT INTO permissions (id, code, description, created_at) VALUES
    ('d0000001-0000-4000-8000-00000000000d', 'reporter_identity:decrypt', 'Authorized decrypt of reporter identity (audited)', CURRENT_TIMESTAMP);

INSERT INTO role_permissions (role_id, permission_id) VALUES
    ('a0000001-0000-4000-8000-000000000003', 'd0000001-0000-4000-8000-00000000000d'),
    ('a0000001-0000-4000-8000-000000000005', 'd0000001-0000-4000-8000-00000000000d');
