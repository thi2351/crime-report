CREATE EXTENSION IF NOT EXISTS btree_gist;

-- Normalize older demo seeds so each demo investigator keeps a single active
-- shift before the non-overlap constraint is enforced.
UPDATE duty_shifts
SET unit_id = 'f0000001-0000-4000-8000-000000000006',
    province_code = '12',
    ward_code = NULL
WHERE user_id = 'b0000001-0000-4000-8000-000000000018'
  AND role_on_duty = 'INVESTIGATOR'
  AND starts_at = TIMESTAMPTZ '2026-01-01 00:00:00+00'
  AND ends_at = TIMESTAMPTZ '2027-01-01 00:00:00+00'
  AND unit_id = 'f0000001-0000-4000-8000-000000000002';

UPDATE duty_shifts
SET unit_id = 'f0000001-0000-4000-8000-000000000007',
    province_code = '12',
    ward_code = NULL
WHERE user_id = 'b0000001-0000-4000-8000-000000000017'
  AND role_on_duty = 'INVESTIGATOR'
  AND starts_at = TIMESTAMPTZ '2026-01-01 00:00:00+00'
  AND ends_at = TIMESTAMPTZ '2027-01-01 00:00:00+00'
  AND unit_id = 'f0000001-0000-4000-8000-000000000002';

UPDATE duty_shifts
SET unit_id = 'f0000001-0000-4000-8000-000000000008',
    province_code = '12',
    ward_code = '7948'
WHERE user_id = 'b0000001-0000-4000-8000-000000000012'
  AND role_on_duty = 'INVESTIGATOR'
  AND starts_at = TIMESTAMPTZ '2026-01-01 00:00:00+00'
  AND ends_at = TIMESTAMPTZ '2027-01-01 00:00:00+00'
  AND unit_id = 'f0000001-0000-4000-8000-000000000001';

UPDATE duty_shifts
SET unit_id = 'f0000001-0000-4000-8000-000000000009',
    province_code = '12',
    ward_code = '2572'
WHERE user_id = 'b0000001-0000-4000-8000-00000000001a'
  AND role_on_duty = 'INVESTIGATOR'
  AND starts_at = TIMESTAMPTZ '2026-01-01 00:00:00+00'
  AND ends_at = TIMESTAMPTZ '2027-01-01 00:00:00+00'
  AND unit_id = 'f0000001-0000-4000-8000-000000000003';

UPDATE duty_shifts
SET unit_id = 'f0000001-0000-4000-8000-00000000000c',
    province_code = '12',
    ward_code = '7692'
WHERE user_id = 'b0000001-0000-4000-8000-00000000001c'
  AND role_on_duty = 'INVESTIGATOR'
  AND starts_at = TIMESTAMPTZ '2026-01-01 00:00:00+00'
  AND ends_at = TIMESTAMPTZ '2027-01-01 00:00:00+00'
  AND unit_id = 'f0000001-0000-4000-8000-000000000004';

UPDATE duty_shifts
SET unit_id = 'f0000001-0000-4000-8000-00000000000d',
    province_code = '12',
    ward_code = '524'
WHERE user_id = 'b0000001-0000-4000-8000-00000000001e'
  AND role_on_duty = 'INVESTIGATOR'
  AND starts_at = TIMESTAMPTZ '2026-01-01 00:00:00+00'
  AND ends_at = TIMESTAMPTZ '2027-01-01 00:00:00+00'
  AND unit_id = 'f0000001-0000-4000-8000-000000000005';

-- Drop legacy duplicate rows left behind by older local databases before the
-- shifts were reassigned in-place.
DELETE FROM duty_shifts
WHERE id IN (
    'e0000001-0000-4000-8000-000000000020'::UUID,
    'e0000001-0000-4000-8000-000000000021'::UUID,
    'e0000001-0000-4000-8000-000000000023'::UUID,
    'e0000001-0000-4000-8000-000000000024'::UUID,
    'e0000001-0000-4000-8000-000000000025'::UUID,
    'e0000001-0000-4000-8000-000000000026'::UUID
);

-- Remove generated Grafana shifts that overlap existing shifts so the exclusion
-- constraint can be added safely on brownfield local databases.
DELETE FROM duty_shifts drop_shift
USING duty_shifts keep_shift
WHERE drop_shift.id >= 'e0000002-0000-4000-8000-000000000001'::UUID
  AND drop_shift.id <> keep_shift.id
  AND drop_shift.user_id = keep_shift.user_id
  AND drop_shift.starts_at < keep_shift.ends_at
  AND drop_shift.ends_at > keep_shift.starts_at
  AND (
      keep_shift.id < 'e0000002-0000-4000-8000-000000000001'::UUID
      OR keep_shift.id < drop_shift.id
  );

ALTER TABLE duty_shifts
    ADD CONSTRAINT duty_shifts_no_overlap
    EXCLUDE USING gist (
        user_id WITH =,
        tstzrange(starts_at, ends_at, '[)') WITH &&
    );
