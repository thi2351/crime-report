-- Police unit crime category specialization junction + demo investigation units (ADR-002 / Story 11.2)

CREATE TABLE police_unit_crime_categories (
    unit_id UUID NOT NULL REFERENCES police_units(id) ON DELETE CASCADE,
    category_id UUID NOT NULL REFERENCES crime_categories(id) ON DELETE CASCADE,
    PRIMARY KEY (unit_id, category_id)
);

CREATE INDEX idx_police_unit_crime_categories_category
    ON police_unit_crime_categories (category_id);

INSERT INTO police_units (
    id, code, name, unit_type, unit_level, parent_unit_id,
    province_code, ward_code, location, is_active, created_at, updated_at
) VALUES (
    'f0000001-0000-4000-8000-000000000006', 'UNIT-PA05', 'PA05 — Phòng ANM TT',
    'INVESTIGATION_OFFICE', 'PROVINCE', 'f0000001-0000-4000-8000-000000000002',
    '12', NULL,
    ST_SetSRID(ST_MakePoint(106.6650, 10.7770), 4326)::geography,
    TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);

INSERT INTO police_units (
    id, code, name, unit_type, unit_level, parent_unit_id,
    province_code, ward_code, location, is_active, created_at, updated_at
) VALUES (
    'f0000001-0000-4000-8000-000000000007', 'UNIT-CID-P12', 'PC-CĐT TP.HCM',
    'INVESTIGATION_OFFICE', 'PROVINCE', 'f0000001-0000-4000-8000-000000000002',
    '12', NULL,
    ST_SetSRID(ST_MakePoint(106.6620, 10.7780), 4326)::geography,
    TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);

INSERT INTO police_unit_crime_categories (unit_id, category_id) VALUES
    ('f0000001-0000-4000-8000-000000000006', 'e0000001-0000-4000-8000-000000000004'),
    ('f0000001-0000-4000-8000-000000000007', 'e0000001-0000-4000-8000-000000000002'),
    ('f0000001-0000-4000-8000-000000000007', 'e0000001-0000-4000-8000-000000000003');

UPDATE police_units
SET parent_unit_id = 'f0000001-0000-4000-8000-000000000002'
WHERE unit_level = 'WARD'
  AND province_code = '12'
  AND parent_unit_id IS NULL;

-- Reassign seeded province investigators to specialized offices instead of
-- double-booking the same demo users across multiple units.
UPDATE duty_shifts
SET unit_id = 'f0000001-0000-4000-8000-000000000006',
    province_code = '12',
    ward_code = NULL
WHERE user_id = 'b0000001-0000-4000-8000-000000000018'
  AND role_on_duty = 'INVESTIGATOR'
  AND starts_at = TIMESTAMPTZ '2026-01-01 00:00:00+00'
  AND ends_at = TIMESTAMPTZ '2027-01-01 00:00:00+00';

UPDATE duty_shifts
SET unit_id = 'f0000001-0000-4000-8000-000000000007',
    province_code = '12',
    ward_code = NULL
WHERE user_id = 'b0000001-0000-4000-8000-000000000017'
  AND role_on_duty = 'INVESTIGATOR'
  AND starts_at = TIMESTAMPTZ '2026-01-01 00:00:00+00'
  AND ends_at = TIMESTAMPTZ '2027-01-01 00:00:00+00';
