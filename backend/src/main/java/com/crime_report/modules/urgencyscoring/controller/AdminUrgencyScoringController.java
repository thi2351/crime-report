package com.crime_report.modules.urgencyscoring.controller;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.crime_report.modules.urgencyscoring.business.command.UpdateUrgencyScoringConfigHandler;
import com.crime_report.modules.urgencyscoring.business.query.GetUrgencyScoringConfigQueryHandler;
import com.crime_report.modules.urgencyscoring.webmodels.UpdateUrgencyScoringConfigRequest;
import com.crime_report.modules.urgencyscoring.webmodels.UrgencyScoringConfigResponse;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/internal/admin/urgency-scoring")
public class AdminUrgencyScoringController {

	private final GetUrgencyScoringConfigQueryHandler getHandler;
	private final UpdateUrgencyScoringConfigHandler updateHandler;

	public AdminUrgencyScoringController(
			GetUrgencyScoringConfigQueryHandler getHandler,
			UpdateUrgencyScoringConfigHandler updateHandler) {
		this.getHandler = getHandler;
		this.updateHandler = updateHandler;
	}

	@PreAuthorize("hasAuthority('crime_category:manage')")
	@GetMapping
	public UrgencyScoringConfigResponse get() {
		return getHandler.handle();
	}

	@PreAuthorize("hasAuthority('crime_category:manage')")
	@PutMapping
	public UrgencyScoringConfigResponse update(@Valid @RequestBody UpdateUrgencyScoringConfigRequest request) {
		return updateHandler.handle(request);
	}
}
