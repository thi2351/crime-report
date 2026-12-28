package com.crime_report.modules.reportCase.unit;

import com.crime_report.modules.reportCase.unit.GetInternalPoliceUnitsQueryHandler;
import com.crime_report.modules.reportCase.unit.PoliceUnitSummaryResponse;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import java.util.List;

@RestController
@RequestMapping("/api/internal/police-units")
public class InternalPoliceUnitController {

	private final GetInternalPoliceUnitsQueryHandler listHandler;

	public InternalPoliceUnitController(GetInternalPoliceUnitsQueryHandler listHandler) {
		this.listHandler = listHandler;
	}

	@PreAuthorize("hasAuthority('report_case:read')")
	@GetMapping
	public List<PoliceUnitSummaryResponse> list(
			@RequestParam(required = false) String provinceCode,
			@RequestParam(required = false) String wardCode) {
		return listHandler.handle(provinceCode, wardCode);
	}
}
