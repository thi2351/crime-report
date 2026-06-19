package com.crime_report.modules.auth.domain;

import java.util.List;
import java.util.UUID;

public record Jurisdiction(
		String scopeLevel,
		String provinceCode,
		String districtCode,
		String wardCode,
		UUID unitId) {

	public static Jurisdiction fromEntity(com.crime_report.modules.auth.docEntities.OfficerJurisdictionEntity entity) {
		return new Jurisdiction(
				entity.getScopeLevel(),
				entity.getProvinceCode(),
				entity.getDistrictCode(),
				entity.getWardCode(),
				entity.getUnitId());
	}
}
