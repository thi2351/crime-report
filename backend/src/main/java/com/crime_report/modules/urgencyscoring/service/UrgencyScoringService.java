package com.crime_report.modules.urgencyscoring.service;

import com.crime_report.modules.reportCase.docEntities.CrimeCategoryEntity;
import com.crime_report.modules.urgencyscoring.docEntities.repository.UrgencyCriterionJdbcRepository;
import com.crime_report.modules.urgencyscoring.docEntities.repository.UrgencyScoringConfigJdbcRepository;
import com.crime_report.modules.urgencyscoring.domain.RuleBasedUrgencyScorer;
import com.crime_report.modules.urgencyscoring.domain.UrgencyAnswerMaps;
import com.crime_report.modules.urgencyscoring.domain.UrgencyLevel;
import com.crime_report.modules.urgencyscoring.domain.UrgencyScoringConfig;
import com.crime_report.shared.exception.Errors;
import com.crime_report.shared.exception.ReportCaseErrors;
import org.springframework.stereotype.Service;

import java.util.Map;

@Service
public class UrgencyScoringService {

	private final UrgencyScoringConfigJdbcRepository configRepository;
	private final UrgencyCriterionJdbcRepository criterionRepository;

	public UrgencyScoringService(
			UrgencyScoringConfigJdbcRepository configRepository,
			UrgencyCriterionJdbcRepository criterionRepository) {
		this.configRepository = configRepository;
		this.criterionRepository = criterionRepository;
	}

	public UrgencyScoringConfig loadConfig() {
		return configRepository.loadConfig();
	}

	public UrgencyScoringResult score(CrimeCategoryEntity category, Map<String, Boolean> answers) {
		var enabledCriteria = criterionRepository.findActiveEnabledForCategory(category.getId());
		try {
			UrgencyAnswerMaps.validateAgainstEnabled(answers, enabledCriteria);
		} catch (IllegalArgumentException e) {
			throw Errors.badRequest(ReportCaseErrors.URGENCY_ANSWER_NOT_ENABLED);
		}
		UrgencyScoringConfig config = loadConfig();
		int urgencyScore = RuleBasedUrgencyScorer.calculate(
				category.getBaseUrgencyScore(),
				answers,
				enabledCriteria);
		UrgencyLevel urgencyLevel = RuleBasedUrgencyScorer.toLevel(urgencyScore, config);
		return new UrgencyScoringResult(urgencyScore, urgencyLevel, answers);
	}

	public record UrgencyScoringResult(int score, UrgencyLevel level, Map<String, Boolean> answers) {
	}
}
