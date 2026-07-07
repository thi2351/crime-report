-- province_code/ward_code across dispatch tables are stringified provinces.id / wards.id
-- (see LocationReferenceValidator) but were never actually constrained to those reference
-- tables — validation only happened in application code. Convert to INTEGER and add real FKs.

ALTER TABLE wards
    ADD CONSTRAINT uq_wards_province_id_id UNIQUE (province_id, id);

-- police_units
ALTER TABLE police_units
    ALTER COLUMN province_code TYPE INTEGER USING province_code::integer,
    ALTER COLUMN ward_code TYPE INTEGER USING ward_code::integer;

ALTER TABLE police_units
    ADD CONSTRAINT fk_police_units_province
        FOREIGN KEY (province_code) REFERENCES provinces(id),
    ADD CONSTRAINT fk_police_units_ward
        FOREIGN KEY (province_code, ward_code) REFERENCES wards(province_id, id);

-- report_cases
ALTER TABLE report_cases
    ALTER COLUMN province_code TYPE INTEGER USING province_code::integer,
    ALTER COLUMN ward_code TYPE INTEGER USING ward_code::integer;

ALTER TABLE report_cases
    ADD CONSTRAINT fk_report_cases_province
        FOREIGN KEY (province_code) REFERENCES provinces(id),
    ADD CONSTRAINT fk_report_cases_ward
        FOREIGN KEY (province_code, ward_code) REFERENCES wards(province_id, id);

-- duty_shifts
ALTER TABLE duty_shifts
    ALTER COLUMN province_code TYPE INTEGER USING province_code::integer,
    ALTER COLUMN ward_code TYPE INTEGER USING ward_code::integer;

ALTER TABLE duty_shifts
    ADD CONSTRAINT fk_duty_shifts_province
        FOREIGN KEY (province_code) REFERENCES provinces(id),
    ADD CONSTRAINT fk_duty_shifts_ward
        FOREIGN KEY (province_code, ward_code) REFERENCES wards(province_id, id);

-- officer_jurisdictions
ALTER TABLE officer_jurisdictions
    ALTER COLUMN province_code TYPE INTEGER USING province_code::integer,
    ALTER COLUMN ward_code TYPE INTEGER USING ward_code::integer;

ALTER TABLE officer_jurisdictions
    ADD CONSTRAINT fk_officer_jurisdictions_province
        FOREIGN KEY (province_code) REFERENCES provinces(id),
    ADD CONSTRAINT fk_officer_jurisdictions_ward
        FOREIGN KEY (province_code, ward_code) REFERENCES wards(province_id, id);
