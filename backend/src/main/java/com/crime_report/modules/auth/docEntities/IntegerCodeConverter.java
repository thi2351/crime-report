package com.crime_report.modules.auth.docEntities;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

/**
 * province_code/ward_code are stored as INTEGER (stringified provinces.id / wards.id, FK-enforced
 * since V28) but every other layer — {@link com.crime_report.modules.auth.domain.Jurisdiction},
 * JWT claims, the frontend — treats them as opaque string codes. Converting here keeps the entity's
 * Java type at String (no ripple elsewhere) while giving Hibernate's {@code ddl-auto: validate} the
 * real column type to check against.
 */
@Converter
public class IntegerCodeConverter implements AttributeConverter<String, Integer> {

	@Override
	public Integer convertToDatabaseColumn(String attribute) {
		return attribute == null ? null : Integer.valueOf(attribute);
	}

	@Override
	public String convertToEntityAttribute(Integer dbData) {
		return dbData == null ? null : dbData.toString();
	}
}
