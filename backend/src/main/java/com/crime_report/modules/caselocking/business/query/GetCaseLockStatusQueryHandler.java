package com.crime_report.modules.caselocking.business.query;

import com.crime_report.modules.caselocking.service.CaseLockService;
import com.crime_report.modules.caselocking.webmodels.CaseLockStatusResponse;
import org.springframework.stereotype.Service;

@Service
public class GetCaseLockStatusQueryHandler {

	private final CaseLockService lockService;

	public GetCaseLockStatusQueryHandler(CaseLockService lockService) {
		this.lockService = lockService;
	}

	public CaseLockStatusResponse handle(GetCaseLockStatusQuery query) {
		return lockService.getStatus(query.caseId())
				.map(status -> new CaseLockStatusResponse(
						status.lockedByOfficerId(),
						status.lockedAt(),
						status.expiresAt(),
						null))
				.orElseGet(CaseLockStatusResponse::unlocked);
	}
}
