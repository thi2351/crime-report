package com.crime_report.modules.urgencyscoring.business.query;

import com.crime_report.modules.reportCase.category.CrimeCategoryJpaRepository;
import com.crime_report.modules.urgencyscoring.docentities.repository.UrgencyCriterionJdbcRepository;
import com.crime_report.modules.urgencyscoring.webmodels.CitizenUrgencyCriterionResponse;
import com.crime_report.shared.exception.Errors;
import com.crime_report.shared.exception.ReportCaseErrors;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class GetCitizenUrgencyCriteriaQueryHandler {

	private final CrimeCategoryJpaRepository categoryRepository;
	private final UrgencyCriterionJdbcRepository criterionRepository;

	public GetCitizenUrgencyCriteriaQueryHandler(
			CrimeCategoryJpaRepository categoryRepository,
			UrgencyCriterionJdbcRepository criterionRepository) {
		this.categoryRepository = categoryRepository;
		this.criterionRepository = criterionRepository;
	}

	@Transactional(readOnly = true)
	@PreAuthorize("hasAuthority('report_case:submit_own')")
	public List<CitizenUrgencyCriterionResponse> handle(String categoryCode) {
		var category = categoryRepository.findByCode(categoryCode)
				.filter(c -> c.isActive() && c.getDeletedAt() == null)
				.orElseThrow(() -> Errors.badRequest(ReportCaseErrors.UNKNOWN_CRIME_CATEGORY));

		return criterionRepository.findActiveForCitizen(category.getId()).stream()
				.map(c -> new CitizenUrgencyCriterionResponse(
						c.code(), c.questionText(), c.sortOrder()))
				.toList();
	}
}
