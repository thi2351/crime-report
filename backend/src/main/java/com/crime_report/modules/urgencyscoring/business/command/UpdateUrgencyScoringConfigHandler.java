package com.crime_report.modules.urgencyscoring.business.command;

import com.crime_report.modules.urgencyscoring.domain.UrgencyLevel;
import com.crime_report.modules.urgencyscoring.docentities.repository.UrgencyScoringConfigJdbcRepository;
import com.crime_report.modules.urgencyscoring.webmodels.UrgencyScoringConfigResponse;
import com.crime_report.modules.urgencyscoring.webmodels.UpdateUrgencyScoringConfigRequest;
import com.crime_report.shared.exception.Errors;
import com.crime_report.shared.exception.ReportCaseErrors;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

@Service
public class UpdateUrgencyScoringConfigHandler {

	private final UrgencyScoringConfigJdbcRepository configRepository;

	public UpdateUrgencyScoringConfigHandler(UrgencyScoringConfigJdbcRepository configRepository) {
		this.configRepository = configRepository;
	}

	@Transactional
	@PreAuthorize("hasAuthority('crime_category:manage')")
	public UrgencyScoringConfigResponse handle(UpdateUrgencyScoringConfigRequest request) {
		validateThresholds(request);
		Instant now = Instant.now();
		configRepository.updateLevelThreshold(UrgencyLevel.CRITICAL, request.thresholdCritical(), now);
		configRepository.updateLevelThreshold(UrgencyLevel.HIGH, request.thresholdHigh(), now);
		configRepository.updateLevelThreshold(UrgencyLevel.MEDIUM, request.thresholdMedium(), now);
		configRepository.updateLevelThreshold(UrgencyLevel.LOW, 0, now);
		return UrgencyScoringConfigResponse.from(configRepository.loadConfig());
	}

	private static void validateThresholds(UpdateUrgencyScoringConfigRequest request) {
		if (request.thresholdCritical() <= request.thresholdHigh()
				|| request.thresholdHigh() <= request.thresholdMedium()) {
			throw Errors.badRequest(ReportCaseErrors.INVALID_URGENCY_THRESHOLDS);
		}
	}
}
