package com.crime_report.modules.dispatch.controller;

import com.crime_report.modules.dispatch.business.query.GetDispatchMatrixQuery;
import com.crime_report.modules.dispatch.business.query.GetDispatchMatrixQueryHandler;
import com.crime_report.modules.dispatch.webmodels.DispatchMatrixResponse;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.UUID;

@RestController
@RequestMapping("/api/internal/dispatch-matrix")
public class InternalDispatchMatrixController {

	private final GetDispatchMatrixQueryHandler queryHandler;

	public InternalDispatchMatrixController(GetDispatchMatrixQueryHandler queryHandler) {
		this.queryHandler = queryHandler;
	}

	@PreAuthorize("hasAuthority('unit_shift:read')")
	@GetMapping
	public DispatchMatrixResponse getMatrix(
			@RequestParam UUID unitId,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant at) {
		return queryHandler.handle(new GetDispatchMatrixQuery(unitId, at));
	}
}
