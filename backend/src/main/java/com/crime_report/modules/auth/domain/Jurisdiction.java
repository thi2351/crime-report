package com.crime_report.modules.auth.domain;

import com.crime_report.modules.auth.docentities.OfficerJurisdictionEntity;
import java.util.List;
import java.util.UUID;

public record Jurisdiction(
		String scopeLevel,
		String provinceCode,
		String districtCode,
		String wardCode,
		UUID unitId) {

	public static Jurisdiction fromEntity(com.crime_report.modules.auth.docentities.OfficerJurisdictionEntity entity) {
		return new Jurisdiction(
				entity.getScopeLevel(),
				entity.getProvinceCode(),
				entity.getDistrictCode(),
				entity.getWardCode(),
				entity.getUnitId());
	}
}
