package com.crime_report.modules.dispatch.controller;

import com.crime_report.modules.dispatch.business.query.GetMyDutyShiftQueryHandler;
import com.crime_report.modules.dispatch.webModels.DutyShiftMeResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/internal/duty-shifts")
public class InternalDutyShiftController {

	private final GetMyDutyShiftQueryHandler queryHandler;

	public InternalDutyShiftController(GetMyDutyShiftQueryHandler queryHandler) {
		this.queryHandler = queryHandler;
	}

	/** PreAuthorize (handler): {@code hasAuthority('report_case:read')} */
	@GetMapping("/me")
	public DutyShiftMeResponse me() {
		return queryHandler.handle();
	}
}
