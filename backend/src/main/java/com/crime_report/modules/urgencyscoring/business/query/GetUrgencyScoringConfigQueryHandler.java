package com.crime_report.modules.urgencyscoring.business.query;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.crime_report.modules.urgencyscoring.service.UrgencyScoringService;
import com.crime_report.modules.urgencyscoring.webModels.UrgencyScoringConfigResponse;

@Service
public class GetUrgencyScoringConfigQueryHandler {

	private final UrgencyScoringService urgencyScoringService;

	public GetUrgencyScoringConfigQueryHandler(UrgencyScoringService urgencyScoringService) {
		this.urgencyScoringService = urgencyScoringService;
	}

	@Transactional(readOnly = true)
	@PreAuthorize("hasAuthority('crime_category:manage')")
	public UrgencyScoringConfigResponse handle() {
		return UrgencyScoringConfigResponse.from(urgencyScoringService.loadConfig());
	}
}
