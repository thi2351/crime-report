-- Ward-level general investigation offices + demo investigator shifts (investigation handoff spec)

ALTER TABLE case_routing_requests DROP CONSTRAINT IF EXISTS case_routing_requests_routing_type_check;
ALTER TABLE case_routing_requests ADD CONSTRAINT case_routing_requests_routing_type_check
    CHECK (routing_type IN ('TRANSFER', 'ESCALATE', 'INVESTIGATION'));

INSERT INTO police_units (
    id, code, name, unit_type, unit_level, parent_unit_id,
    province_code, ward_code, location, is_active, created_at, updated_at
) VALUES
    ('f0000001-0000-4000-8000-000000000008', 'UNIT-INV-W7948', 'Phòng ĐT — Phường Bến Thành',
     'INVESTIGATION_OFFICE', 'WARD', 'f0000001-0000-4000-8000-000000000001',
     '12', '7948',
     ST_SetSRID(ST_MakePoint(106.6975, 10.7725), 4326)::geography,
     TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    ('f0000001-0000-4000-8000-000000000009', 'UNIT-INV-W2572', 'Phòng ĐT — Phường Bàn Cờ',
     'INVESTIGATION_OFFICE', 'WARD', 'f0000001-0000-4000-8000-000000000003',
     '12', '2572',
     ST_SetSRID(ST_MakePoint(106.6885, 10.7755), 4326)::geography,
     TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    ('f0000001-0000-4000-8000-00000000000c', 'UNIT-INV-W7692', 'Phòng ĐT — Phường Sài Gòn',
     'INVESTIGATION_OFFICE', 'WARD', 'f0000001-0000-4000-8000-000000000004',
     '12', '7692',
     ST_SetSRID(ST_MakePoint(106.6955, 10.7785), 4326)::geography,
     TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    ('f0000001-0000-4000-8000-00000000000d', 'UNIT-INV-W524', 'Phòng ĐT — Phường Xóm Chiếu',
     'INVESTIGATION_OFFICE', 'WARD', 'f0000001-0000-4000-8000-000000000005',
     '12', '524',
     ST_SetSRID(ST_MakePoint(106.7055, 10.7625), 4326)::geography,
     TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);

INSERT INTO officer_jurisdictions (id, user_id, scope_level, province_code, ward_code, unit_id, created_at) VALUES
    ('c0000001-0000-4000-8000-00000000001f', 'b0000001-0000-4000-8000-000000000012',
     'WARD', '12', '7948', 'f0000001-0000-4000-8000-000000000008', CURRENT_TIMESTAMP),
    ('c0000001-0000-4000-8000-000000000021', 'b0000001-0000-4000-8000-000000000018',
     'PROVINCE', '12', NULL, 'f0000001-0000-4000-8000-000000000006', CURRENT_TIMESTAMP);

-- Reassign one seeded investigator per ward to the dedicated investigation office
-- rather than creating overlapping shifts on top of the general-police roster.
UPDATE duty_shifts
SET unit_id = 'f0000001-0000-4000-8000-000000000008',
    province_code = '12',
    ward_code = '7948'
WHERE user_id = 'b0000001-0000-4000-8000-000000000012'
  AND role_on_duty = 'INVESTIGATOR'
  AND starts_at = TIMESTAMPTZ '2026-01-01 00:00:00+00'
  AND ends_at = TIMESTAMPTZ '2027-01-01 00:00:00+00';

UPDATE duty_shifts
SET unit_id = 'f0000001-0000-4000-8000-000000000009',
    province_code = '12',
    ward_code = '2572'
WHERE user_id = 'b0000001-0000-4000-8000-00000000001a'
  AND role_on_duty = 'INVESTIGATOR'
  AND starts_at = TIMESTAMPTZ '2026-01-01 00:00:00+00'
  AND ends_at = TIMESTAMPTZ '2027-01-01 00:00:00+00';

UPDATE duty_shifts
SET unit_id = 'f0000001-0000-4000-8000-00000000000c',
    province_code = '12',
    ward_code = '7692'
WHERE user_id = 'b0000001-0000-4000-8000-00000000001c'
  AND role_on_duty = 'INVESTIGATOR'
  AND starts_at = TIMESTAMPTZ '2026-01-01 00:00:00+00'
  AND ends_at = TIMESTAMPTZ '2027-01-01 00:00:00+00';

UPDATE duty_shifts
SET unit_id = 'f0000001-0000-4000-8000-00000000000d',
    province_code = '12',
    ward_code = '524'
WHERE user_id = 'b0000001-0000-4000-8000-00000000001e'
  AND role_on_duty = 'INVESTIGATOR'
  AND starts_at = TIMESTAMPTZ '2026-01-01 00:00:00+00'
  AND ends_at = TIMESTAMPTZ '2027-01-01 00:00:00+00';
