package com.crime_report.modules.urgencyscoring.business.command;

import com.crime_report.modules.urgencyscoring.docEntities.repository.UrgencyCriterionJdbcRepository;
import com.crime_report.modules.urgencyscoring.domain.UrgencyCriterion;
import com.crime_report.modules.urgencyscoring.service.CategoryUrgencyCriterionService;
import com.crime_report.modules.urgencyscoring.webModels.CreateUrgencyCriterionRequest;
import com.crime_report.modules.urgencyscoring.webModels.UrgencyCriterionMapper;
import com.crime_report.modules.urgencyscoring.webModels.UrgencyCriterionResponse;
import com.crime_report.shared.exception.Errors;
import com.crime_report.shared.exception.ReportCaseErrors;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

@Service
public class CreateUrgencyCriterionHandler {

	private final UrgencyCriterionJdbcRepository criterionRepository;
	private final CategoryUrgencyCriterionService categoryCriterionService;

	public CreateUrgencyCriterionHandler(
			UrgencyCriterionJdbcRepository criterionRepository,
			CategoryUrgencyCriterionService categoryCriterionService) {
		this.criterionRepository = criterionRepository;
		this.categoryCriterionService = categoryCriterionService;
	}

	@Transactional
	@PreAuthorize("hasAuthority('crime_category:manage')")
	public UrgencyCriterionResponse handle(CreateUrgencyCriterionRequest request) {
		String code = request.code().trim().toUpperCase();
		if (criterionRepository.existsByCode(code)) {
			throw Errors.badRequest(ReportCaseErrors.URGENCY_CRITERION_DUPLICATE_CODE);
		}
		Instant now = Instant.now();
		var criterion = new UrgencyCriterion(
				code,
				request.label().trim(),
				request.questionText().trim(),
				request.weight(),
				request.sortOrder(),
				request.active() == null || request.active(),
				now);
		criterionRepository.insert(criterion);
		if (criterion.active()) {
			categoryCriterionService.enableCriterionForAllCategories(code);
		}
		return UrgencyCriterionMapper.toResponse(criterion);
	}
}
