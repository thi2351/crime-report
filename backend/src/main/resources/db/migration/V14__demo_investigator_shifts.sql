-- Demo: Ben Thanh (7948) investigator roster — one on-duty shift per crime-category desk (10.5 auto-staff / load-balance)
-- investigator.demo (CYBER) already seeded in V12; investigator.demo2 (SOCIAL_ORDER) in V4; this adds demo3–demo4.

INSERT INTO users (id, username, email, password_hash, account_type, is_active, created_at, updated_at) VALUES
    ('b0000001-0000-4000-8000-000000000012', 'investigator.demo3', 'investigator3@demo.local',
     '$2a$10$JIhNM2sr0iSaIoSl93Dic.mJZyvkRYoEp5.tqz73aI5l77FD3W.d6', 'internal', TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    ('b0000001-0000-4000-8000-000000000013', 'investigator.demo4', 'investigator4@demo.local',
     '$2a$10$JIhNM2sr0iSaIoSl93Dic.mJZyvkRYoEp5.tqz73aI5l77FD3W.d6', 'internal', TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);

INSERT INTO user_roles (user_id, role_id) VALUES
    ('b0000001-0000-4000-8000-000000000012', 'a0000001-0000-4000-8000-000000000003'),
    ('b0000001-0000-4000-8000-000000000013', 'a0000001-0000-4000-8000-000000000003');

INSERT INTO officer_jurisdictions (id, user_id, scope_level, province_code, ward_code, unit_id, created_at) VALUES
    ('c0000001-0000-4000-8000-000000000012', 'b0000001-0000-4000-8000-000000000012',
     'WARD', '12', '7948', 'f0000001-0000-4000-8000-000000000001', CURRENT_TIMESTAMP),
    ('c0000001-0000-4000-8000-000000000013', 'b0000001-0000-4000-8000-000000000013',
     'WARD', '12', '7948', 'f0000001-0000-4000-8000-000000000001', CURRENT_TIMESTAMP);

INSERT INTO duty_shifts (
    id, user_id, unit_id, role_on_duty, province_code, ward_code,
    starts_at, ends_at, desk_type, created_at
) VALUES
    ('e0000001-0000-4000-8000-000000000005',
     'b0000001-0000-4000-8000-000000000004',
     'f0000001-0000-4000-8000-000000000001',
     'INVESTIGATOR', '12', '7948',
     TIMESTAMPTZ '2026-01-01 00:00:00+00', TIMESTAMPTZ '2027-01-01 00:00:00+00',
     'SOCIAL_ORDER', CURRENT_TIMESTAMP),
    ('e0000001-0000-4000-8000-000000000006',
     'b0000001-0000-4000-8000-000000000012',
     'f0000001-0000-4000-8000-000000000001',
     'INVESTIGATOR', '12', '7948',
     TIMESTAMPTZ '2026-01-01 00:00:00+00', TIMESTAMPTZ '2027-01-01 00:00:00+00',
     'DRUGS', CURRENT_TIMESTAMP),
    ('e0000001-0000-4000-8000-000000000007',
     'b0000001-0000-4000-8000-000000000013',
     'f0000001-0000-4000-8000-000000000001',
     'INVESTIGATOR', '12', '7948',
     TIMESTAMPTZ '2026-01-01 00:00:00+00', TIMESTAMPTZ '2027-01-01 00:00:00+00',
     'ECONOMIC', CURRENT_TIMESTAMP);
