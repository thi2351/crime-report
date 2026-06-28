package com.crime_report.modules.dispatch.business.query;

import com.crime_report.modules.auth.service.CurrentUserService;
import com.crime_report.modules.dispatch.docentities.repository.DispatchQueryRepository;
import com.crime_report.modules.dispatch.webModels.DutyShiftMeResponse;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;

@Service
public class GetMyDutyShiftQueryHandler {

	private final CurrentUserService currentUserService;
	private final DispatchQueryRepository dispatchQueryRepository;

	public GetMyDutyShiftQueryHandler(
			CurrentUserService currentUserService,
			DispatchQueryRepository dispatchQueryRepository) {
		this.currentUserService = currentUserService;
		this.dispatchQueryRepository = dispatchQueryRepository;
	}

	@PreAuthorize("hasAuthority('report_case:read')")
	public DutyShiftMeResponse handle() {
		var user = currentUserService.requireCurrentUser();
		return dispatchQueryRepository.findActiveShiftForUser(user.id())
				.map(DutyShiftMeResponse::from)
				.orElseGet(DutyShiftMeResponse::offDuty);
	}
}
