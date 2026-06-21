-- Evidence upload governance: citizen visibility + uploader audit + permissions

ALTER TABLE evidence_files
    ADD COLUMN visible_to_citizen BOOLEAN NOT NULL DEFAULT TRUE;

ALTER TABLE evidence_files
    ADD COLUMN uploaded_by_user_id UUID;

ALTER TABLE evidence_files
    ADD COLUMN uploader_type TEXT NOT NULL DEFAULT 'CITIZEN';

INSERT INTO permissions (id, code, description, created_at) VALUES
    ('d0000001-0000-4000-8000-00000000000e', 'evidence:upload_own', 'Citizen upload evidence on own open case', CURRENT_TIMESTAMP),
    ('d0000001-0000-4000-8000-00000000000f', 'evidence:upload_assigned', 'Officer upload evidence on assigned open case', CURRENT_TIMESTAMP);

INSERT INTO role_permissions (role_id, permission_id) VALUES
    ('a0000001-0000-4000-8000-000000000001', 'd0000001-0000-4000-8000-00000000000e'),
    ('a0000001-0000-4000-8000-000000000002', 'd0000001-0000-4000-8000-00000000000f'),
    ('a0000001-0000-4000-8000-000000000003', 'd0000001-0000-4000-8000-00000000000f'),
    ('a0000001-0000-4000-8000-000000000006', 'd0000001-0000-4000-8000-00000000000e'),
    ('a0000001-0000-4000-8000-000000000006', 'd0000001-0000-4000-8000-00000000000f');
