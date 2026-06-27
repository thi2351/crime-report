package com.crime_report.modules.location.service;

import com.crime_report.shared.exception.ReportCaseErrors;

import com.crime_report.modules.location.docEntities.repository.LocationJdbcRepository;
import com.crime_report.shared.exception.Errors;
import org.springframework.stereotype.Service;

/**
 * Validates DVHC province/ward codes against reference tables before case persistence.
 * Codes are stringified {@code provinces.id} / {@code wards.id} for dispatch jurisdiction queries.
 */
@Service
public class LocationReferenceValidator {

	public record ValidatedLocationCodes(String provinceCode, String wardCode) {
	}

	private final LocationJdbcRepository locationRepository;

	public LocationReferenceValidator(LocationJdbcRepository locationRepository) {
		this.locationRepository = locationRepository;
	}

	public ValidatedLocationCodes requireValid(String provinceCode, String wardCode) {
		if (provinceCode == null || provinceCode.isBlank()) {
			throw Errors.badRequest(ReportCaseErrors.PROVINCE_CODE_REQUIRED);
		}
		if (wardCode == null || wardCode.isBlank()) {
			throw Errors.badRequest(ReportCaseErrors.WARD_CODE_REQUIRED);
		}

		String normalizedProvinceCode = provinceCode.trim();
		String normalizedWardCode = wardCode.trim();

		locationRepository.findProvinceByCode(normalizedProvinceCode)
				.orElseThrow(() -> Errors.badRequest(ReportCaseErrors.UNKNOWN_PROVINCE_CODE));

		locationRepository.findWardByCodeInProvince(normalizedWardCode, normalizedProvinceCode)
				.orElseThrow(() -> Errors.badRequest(ReportCaseErrors.UNKNOWN_WARD_CODE));

		return new ValidatedLocationCodes(normalizedProvinceCode, normalizedWardCode);
	}
}
