-- Grant case edit lock to duty officers (verification workflow on unit queue).
INSERT INTO role_permissions (role_id, permission_id)
SELECT 'a0000001-0000-4000-8000-000000000002', 'd0000001-0000-4000-8000-00000000000a'
WHERE NOT EXISTS (
    SELECT 1 FROM role_permissions
    WHERE role_id = 'a0000001-0000-4000-8000-000000000002'
      AND permission_id = 'd0000001-0000-4000-8000-00000000000a'
);
