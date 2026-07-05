-- Police unit taxonomy: unit_level, parent_unit_id, normalized unit_type (ADR-002 / Story 11.1)

ALTER TABLE police_units
    ADD COLUMN unit_level TEXT NOT NULL DEFAULT 'WARD',
    ADD COLUMN parent_unit_id UUID REFERENCES police_units(id);

UPDATE police_units
SET unit_level = 'WARD', unit_type = 'GENERAL_POLICE'
WHERE unit_type = 'WARD_POLICE';

UPDATE police_units
SET unit_level = 'PROVINCE', unit_type = 'GENERAL_POLICE'
WHERE unit_type = 'PROVINCIAL_POLICE';

-- V4+ seeds may already insert GENERAL_POLICE; infer level from geography
UPDATE police_units
SET unit_level = 'PROVINCE'
WHERE unit_type = 'GENERAL_POLICE'
  AND (ward_code IS NULL OR ward_code = '');

UPDATE police_units
SET unit_level = 'WARD'
WHERE unit_type = 'GENERAL_POLICE'
  AND ward_code IS NOT NULL
  AND ward_code <> '';

ALTER TABLE police_units
    ADD CONSTRAINT chk_police_units_unit_level
        CHECK (unit_level IN ('WARD', 'PROVINCE', 'MINISTRY')),
    ADD CONSTRAINT chk_police_units_unit_type
        CHECK (unit_type IN ('GENERAL_POLICE', 'INVESTIGATION_OFFICE'));
