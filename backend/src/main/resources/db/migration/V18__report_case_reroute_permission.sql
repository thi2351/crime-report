-- Story 10.12: dedicated permission for case routing (initiate / accept / reject)

INSERT INTO permissions (id, code, description, created_at) VALUES
    ('d0000001-0000-4000-8000-000000000010', 'report_case:reroute', 'Propose or resolve case routing requests', CURRENT_TIMESTAMP);

INSERT INTO role_permissions (role_id, permission_id) VALUES
    ('a0000001-0000-4000-8000-000000000002', 'd0000001-0000-4000-8000-000000000010'),
    ('a0000001-0000-4000-8000-000000000003', 'd0000001-0000-4000-8000-000000000010'),
    ('a0000001-0000-4000-8000-000000000005', 'd0000001-0000-4000-8000-000000000010'),
    ('a0000001-0000-4000-8000-000000000006', 'd0000001-0000-4000-8000-000000000010');
