package com.crime_report.modules.urgencyscoring.webModels;

import com.crime_report.modules.urgencyscoring.domain.UrgencyCriterion;

public final class UrgencyCriterionMapper {

	private UrgencyCriterionMapper() {
	}

	public static UrgencyCriterionResponse toResponse(UrgencyCriterion criterion) {
		return new UrgencyCriterionResponse(
				criterion.code(),
				criterion.label(),
				criterion.questionText(),
				criterion.weight(),
				criterion.sortOrder(),
				criterion.active(),
				criterion.updatedAt());
	}
}
