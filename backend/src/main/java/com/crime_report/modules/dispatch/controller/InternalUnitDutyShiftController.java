package com.crime_report.modules.dispatch.controller;

import com.crime_report.modules.dispatch.business.command.CreateDutyShiftCommand;
import com.crime_report.modules.dispatch.business.command.CreateDutyShiftHandler;
import com.crime_report.modules.dispatch.business.query.ListDutyShiftsQuery;
import com.crime_report.modules.dispatch.business.query.ListDutyShiftsQueryHandler;
import com.crime_report.modules.dispatch.webmodels.CreateDutyShiftRequest;
import com.crime_report.modules.dispatch.webmodels.DutyShiftResponse;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/internal/units/{unitId}/duty-shifts")
public class InternalUnitDutyShiftController {

	private final ListDutyShiftsQueryHandler listHandler;
	private final CreateDutyShiftHandler createHandler;

	public InternalUnitDutyShiftController(
			ListDutyShiftsQueryHandler listHandler,
			CreateDutyShiftHandler createHandler) {
		this.listHandler = listHandler;
		this.createHandler = createHandler;
	}

	@PreAuthorize("hasAuthority('unit_shift:read')")
	@GetMapping
	public List<DutyShiftResponse> listByUnit(
			@PathVariable UUID unitId,
			@RequestParam(required = false) UUID userId,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to,
			@RequestParam(required = false) Boolean activeOnly,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant at) {
		return listHandler.handle(new ListDutyShiftsQuery(unitId, userId, from, to, activeOnly, at));
	}

	@PreAuthorize("hasAuthority('unit_shift:modify')")
	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	public DutyShiftResponse create(
			@PathVariable UUID unitId,
			@Valid @RequestBody CreateDutyShiftRequest request) {
		return createHandler.handle(new CreateDutyShiftCommand(
				unitId,
				request.userId(),
				request.roleOnDuty(),
				request.startsAt(),
				request.endsAt()));
	}
}
