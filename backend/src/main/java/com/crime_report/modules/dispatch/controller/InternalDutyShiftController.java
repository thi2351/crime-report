package com.crime_report.modules.dispatch.controller;

import com.crime_report.modules.dispatch.business.command.DeleteDutyShiftCommand;
import com.crime_report.modules.dispatch.business.command.DeleteDutyShiftHandler;
import com.crime_report.modules.dispatch.business.command.UpdateDutyShiftCommand;
import com.crime_report.modules.dispatch.business.command.UpdateDutyShiftHandler;
import com.crime_report.modules.dispatch.business.query.GetMyDutyShiftQueryHandler;
import com.crime_report.modules.dispatch.business.query.ListDutyShiftsQuery;
import com.crime_report.modules.dispatch.business.query.ListDutyShiftsQueryHandler;
import com.crime_report.modules.dispatch.webmodels.DutyShiftMeResponse;
import com.crime_report.modules.dispatch.webmodels.DutyShiftResponse;
import com.crime_report.modules.dispatch.webmodels.UpdateDutyShiftRequest;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/internal/duty-shifts")
public class InternalDutyShiftController {

	private final GetMyDutyShiftQueryHandler myShiftHandler;
	private final ListDutyShiftsQueryHandler listHandler;
	private final UpdateDutyShiftHandler updateHandler;
	private final DeleteDutyShiftHandler deleteHandler;

	public InternalDutyShiftController(
			GetMyDutyShiftQueryHandler myShiftHandler,
			ListDutyShiftsQueryHandler listHandler,
			UpdateDutyShiftHandler updateHandler,
			DeleteDutyShiftHandler deleteHandler) {
		this.myShiftHandler = myShiftHandler;
		this.listHandler = listHandler;
		this.updateHandler = updateHandler;
		this.deleteHandler = deleteHandler;
	}

	/** PreAuthorize (handler): {@code hasAuthority('unit_shift:read')} */
	@GetMapping("/me")
	public DutyShiftMeResponse me() {
		return myShiftHandler.handle();
	}

	/** PreAuthorize (handler): {@code hasAuthority('unit_shift:read')} */
	@GetMapping
	public List<DutyShiftResponse> list(
			@RequestParam(required = false) UUID unitId,
			@RequestParam(required = false) UUID userId,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to,
			@RequestParam(required = false) Boolean activeOnly,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant at) {
		return listHandler.handle(new ListDutyShiftsQuery(unitId, userId, from, to, activeOnly, at));
	}

	/** PreAuthorize (handler): {@code hasAuthority('unit_shift:modify')} */
	@PatchMapping("/{shiftId}")
	public DutyShiftResponse update(
			@PathVariable UUID shiftId,
			@Valid @RequestBody UpdateDutyShiftRequest request) {
		return updateHandler.handle(new UpdateDutyShiftCommand(
				shiftId, request.startsAt(), request.endsAt()));
	}

	/** PreAuthorize (handler): {@code hasAuthority('unit_shift:modify')} */
	@DeleteMapping("/{shiftId}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void delete(@PathVariable UUID shiftId) {
		deleteHandler.handle(new DeleteDutyShiftCommand(shiftId));
	}
}
