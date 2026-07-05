package com.crime_report.modules.reportCase.controller;

import com.crime_report.shared.exception.RoutingErrors;

import java.util.List;
import java.util.UUID;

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

import jakarta.validation.Valid;

import com.crime_report.modules.reportCase.business.command.AcceptCaseRoutingRequestCommand;
import com.crime_report.modules.reportCase.business.command.AcceptCaseRoutingRequestHandler;
import com.crime_report.modules.reportCase.business.command.InitiateCaseRoutingRequestCommand;
import com.crime_report.modules.reportCase.business.command.InitiateCaseRoutingRequestHandler;
import com.crime_report.modules.reportCase.business.command.RejectCaseRoutingRequestCommand;
import com.crime_report.modules.reportCase.business.command.RejectCaseRoutingRequestHandler;
import com.crime_report.modules.reportCase.business.query.GetRoutingTargetUnitsQueryHandler;
import com.crime_report.modules.reportCase.business.query.ListPendingRoutingRequestsQueryHandler;
import com.crime_report.modules.reportCase.domain.RoutingRequestStatus;
import com.crime_report.modules.reportCase.webModels.InitiateCaseRoutingRequest;
import com.crime_report.modules.reportCase.webModels.InitiateCaseRoutingResponse;
import com.crime_report.modules.reportCase.webModels.PendingRoutingRequestResponse;
import com.crime_report.modules.reportCase.webModels.RejectCaseRoutingRequest;
import com.crime_report.modules.reportCase.webModels.RoutingTargetUnitsResponse;
import com.crime_report.shared.exception.Errors;

/**
 * Case routing HTTP API (story 10.12).
 * <p>
 * {@code @PreAuthorize} and {@code @Valid} live here at the HTTP boundary.
 * Handlers contain domain validation ({@code ValidationErrors}) and business logic only.
 */
@RestController
@RequestMapping("/api/internal")
public class InternalCaseRoutingController {

	private final ListPendingRoutingRequestsQueryHandler listHandler;
	private final AcceptCaseRoutingRequestHandler acceptHandler;
	private final RejectCaseRoutingRequestHandler rejectHandler;
	private final InitiateCaseRoutingRequestHandler initiateHandler;
	private final GetRoutingTargetUnitsQueryHandler targetUnitsHandler;

	public InternalCaseRoutingController(
			ListPendingRoutingRequestsQueryHandler listHandler,
			AcceptCaseRoutingRequestHandler acceptHandler,
			RejectCaseRoutingRequestHandler rejectHandler,
			InitiateCaseRoutingRequestHandler initiateHandler,
			GetRoutingTargetUnitsQueryHandler targetUnitsHandler) {
		this.listHandler = listHandler;
		this.acceptHandler = acceptHandler;
		this.rejectHandler = rejectHandler;
		this.initiateHandler = initiateHandler;
		this.targetUnitsHandler = targetUnitsHandler;
	}

	@GetMapping("/report-cases/{caseId}/routing-target-units")
	@PreAuthorize("hasAuthority('report_case:read')")
	public RoutingTargetUnitsResponse routingTargetUnits(@PathVariable UUID caseId) {
		return targetUnitsHandler.handle(caseId);
	}

	@PostMapping("/report-cases/{caseId}/routing-requests")
	@ResponseStatus(HttpStatus.CREATED)
	@PreAuthorize("hasAuthority('report_case:reroute')")
	public InitiateCaseRoutingResponse initiate(
			@PathVariable UUID caseId,
			@Valid @RequestBody InitiateCaseRoutingRequest request) {
		UUID routingRequestId = initiateHandler.handle(new InitiateCaseRoutingRequestCommand(
				caseId,
				request.targetUnitId(),
				request.reason(),
				request.version()));
		return new InitiateCaseRoutingResponse(routingRequestId);
	}

	@GetMapping("/routing-requests")
	@PreAuthorize("hasAuthority('report_case:read')")
	public List<PendingRoutingRequestResponse> listPending(
			@RequestParam(defaultValue = "PENDING") String status) {
		final RoutingRequestStatus routingStatus;
		try {
			routingStatus = RoutingRequestStatus.valueOf(status.toUpperCase());
		}
		catch (IllegalArgumentException ex) {
			throw Errors.badRequest(RoutingErrors.ROUTING_REQUEST_STATUS_INVALID);
		}
		return listHandler.handle(routingStatus);
	}

	@PostMapping("/routing-requests/{routingRequestId}/accept")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	@PreAuthorize("hasAuthority('report_case:reroute')")
	public void accept(@PathVariable UUID routingRequestId) {
		acceptHandler.handle(new AcceptCaseRoutingRequestCommand(routingRequestId));
	}

	@PostMapping("/routing-requests/{routingRequestId}/reject")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	@PreAuthorize("hasAuthority('report_case:reroute')")
	public void reject(
			@PathVariable UUID routingRequestId,
			@RequestBody(required = false) RejectCaseRoutingRequest request) {
		String reason = request == null ? null : request.reason();
		rejectHandler.handle(new RejectCaseRoutingRequestCommand(routingRequestId, reason));
	}
}
