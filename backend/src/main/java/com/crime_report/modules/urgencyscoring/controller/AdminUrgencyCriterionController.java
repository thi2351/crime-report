package com.crime_report.modules.urgencyscoring.controller;

import com.crime_report.modules.urgencyscoring.business.command.CreateUrgencyCriterionHandler;
import com.crime_report.modules.urgencyscoring.business.command.UpdateUrgencyCriterionHandler;
import com.crime_report.modules.urgencyscoring.business.query.ListUrgencyCriteriaQueryHandler;
import com.crime_report.modules.urgencyscoring.webmodels.CreateUrgencyCriterionRequest;
import com.crime_report.modules.urgencyscoring.webmodels.UpdateUrgencyCriterionRequest;
import com.crime_report.modules.urgencyscoring.webmodels.UrgencyCriterionResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/internal/admin/urgency-criteria")
public class AdminUrgencyCriterionController {

	private final ListUrgencyCriteriaQueryHandler listHandler;
	private final CreateUrgencyCriterionHandler createHandler;
	private final UpdateUrgencyCriterionHandler updateHandler;

	public AdminUrgencyCriterionController(
			ListUrgencyCriteriaQueryHandler listHandler,
			CreateUrgencyCriterionHandler createHandler,
			UpdateUrgencyCriterionHandler updateHandler) {
		this.listHandler = listHandler;
		this.createHandler = createHandler;
		this.updateHandler = updateHandler;
	}

	@PreAuthorize("hasAuthority('crime_category:manage')")
	@GetMapping
	public List<UrgencyCriterionResponse> list() {
		return listHandler.handle();
	}

	@PreAuthorize("hasAuthority('crime_category:manage')")
	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	public UrgencyCriterionResponse create(@Valid @RequestBody CreateUrgencyCriterionRequest request) {
		return createHandler.handle(request);
	}

	@PreAuthorize("hasAuthority('crime_category:manage')")
	@PatchMapping("/{code}")
	public UrgencyCriterionResponse update(
			@PathVariable String code,
			@Valid @RequestBody UpdateUrgencyCriterionRequest request) {
		return updateHandler.handle(code, request);
	}
}
