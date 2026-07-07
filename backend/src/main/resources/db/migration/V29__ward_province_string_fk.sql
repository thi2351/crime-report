-- V28 made province_code/ward_code INTEGER to get a real FK, but every other layer of this
-- system — Java DTOs, JWT claims, the frontend — treats these as opaque string codes. That
-- mismatch turned into a whack-a-mole of "operator/column is of type integer but expression is
-- of type character varying" errors across WHERE clauses, INSERT/UPDATE statements, and even the
-- Grafana dashboard's raw SQL. This migration keeps the FK guarantee but reverts the wire type to
-- TEXT everywhere, by giving provinces/wards a generated TEXT shadow column to FK against.

ALTER TABLE provinces ADD COLUMN code TEXT GENERATED ALWAYS AS (id::text) STORED;
ALTER TABLE provinces ADD CONSTRAINT uq_provinces_code UNIQUE (code);

ALTER TABLE wards ADD COLUMN code TEXT GENERATED ALWAYS AS (id::text) STORED;
ALTER TABLE wards ADD COLUMN province_code TEXT GENERATED ALWAYS AS (province_id::text) STORED;
ALTER TABLE wards ADD CONSTRAINT uq_wards_province_code_code UNIQUE (province_code, code);

-- police_units
ALTER TABLE police_units DROP CONSTRAINT fk_police_units_province;
ALTER TABLE police_units DROP CONSTRAINT fk_police_units_ward;
ALTER TABLE police_units
    ALTER COLUMN province_code TYPE TEXT USING province_code::text,
    ALTER COLUMN ward_code TYPE TEXT USING ward_code::text;
ALTER TABLE police_units
    ADD CONSTRAINT fk_police_units_province
        FOREIGN KEY (province_code) REFERENCES provinces(code),
    ADD CONSTRAINT fk_police_units_ward
        FOREIGN KEY (province_code, ward_code) REFERENCES wards(province_code, code);

-- report_cases
ALTER TABLE report_cases DROP CONSTRAINT fk_report_cases_province;
ALTER TABLE report_cases DROP CONSTRAINT fk_report_cases_ward;
ALTER TABLE report_cases
    ALTER COLUMN province_code TYPE TEXT USING province_code::text,
    ALTER COLUMN ward_code TYPE TEXT USING ward_code::text;
ALTER TABLE report_cases
    ADD CONSTRAINT fk_report_cases_province
        FOREIGN KEY (province_code) REFERENCES provinces(code),
    ADD CONSTRAINT fk_report_cases_ward
        FOREIGN KEY (province_code, ward_code) REFERENCES wards(province_code, code);

-- duty_shifts
ALTER TABLE duty_shifts DROP CONSTRAINT fk_duty_shifts_province;
ALTER TABLE duty_shifts DROP CONSTRAINT fk_duty_shifts_ward;
ALTER TABLE duty_shifts
    ALTER COLUMN province_code TYPE TEXT USING province_code::text,
    ALTER COLUMN ward_code TYPE TEXT USING ward_code::text;
ALTER TABLE duty_shifts
    ADD CONSTRAINT fk_duty_shifts_province
        FOREIGN KEY (province_code) REFERENCES provinces(code),
    ADD CONSTRAINT fk_duty_shifts_ward
        FOREIGN KEY (province_code, ward_code) REFERENCES wards(province_code, code);

-- officer_jurisdictions
ALTER TABLE officer_jurisdictions DROP CONSTRAINT fk_officer_jurisdictions_province;
ALTER TABLE officer_jurisdictions DROP CONSTRAINT fk_officer_jurisdictions_ward;
ALTER TABLE officer_jurisdictions
    ALTER COLUMN province_code TYPE TEXT USING province_code::text,
    ALTER COLUMN ward_code TYPE TEXT USING ward_code::text;
ALTER TABLE officer_jurisdictions
    ADD CONSTRAINT fk_officer_jurisdictions_province
        FOREIGN KEY (province_code) REFERENCES provinces(code),
    ADD CONSTRAINT fk_officer_jurisdictions_ward
        FOREIGN KEY (province_code, ward_code) REFERENCES wards(province_code, code);

-- Now safe to drop: the V28 composite unique was only kept alive by the FKs just replaced above.
ALTER TABLE wards DROP CONSTRAINT uq_wards_province_id_id;
