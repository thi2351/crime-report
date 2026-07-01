package com.crime_report.modules.urgencyscoring.business.command;

import com.crime_report.modules.urgencyscoring.docEntities.repository.UrgencyCriterionJdbcRepository;
import com.crime_report.modules.urgencyscoring.domain.UrgencyCriterion;
import com.crime_report.modules.urgencyscoring.webModels.UpdateUrgencyCriterionRequest;
import com.crime_report.modules.urgencyscoring.webModels.UrgencyCriterionMapper;
import com.crime_report.modules.urgencyscoring.webModels.UrgencyCriterionResponse;
import com.crime_report.shared.exception.Errors;
import com.crime_report.shared.exception.ReportCaseErrors;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

@Service
public class UpdateUrgencyCriterionHandler {

	private final UrgencyCriterionJdbcRepository criterionRepository;

	public UpdateUrgencyCriterionHandler(UrgencyCriterionJdbcRepository criterionRepository) {
		this.criterionRepository = criterionRepository;
	}

	@Transactional
	@PreAuthorize("hasAuthority('crime_category:manage')")
	public UrgencyCriterionResponse handle(String code, UpdateUrgencyCriterionRequest request) {
		String normalized = code.trim().toUpperCase();
		var existing = criterionRepository.findByCode(normalized)
				.orElseThrow(() -> Errors.notFound(ReportCaseErrors.URGENCY_CRITERION_NOT_FOUND));

		String label = request.label() != null ? request.label().trim() : existing.label();
		String questionText = request.questionText() != null ? request.questionText().trim() : existing.questionText();
		int weight = request.weight() != null ? request.weight() : existing.weight();
		int sortOrder = request.sortOrder() != null ? request.sortOrder() : existing.sortOrder();
		boolean active = request.active() != null ? request.active() : existing.active();

		if (weight < 0 || weight > 100) {
			throw Errors.badRequest(ReportCaseErrors.INVALID_URGENCY_CRITERION_WEIGHT);
		}

		var updated = new UrgencyCriterion(
				normalized, label, questionText, weight, sortOrder, active, Instant.now());
		criterionRepository.update(updated);
		return UrgencyCriterionMapper.toResponse(updated);
	}
}
