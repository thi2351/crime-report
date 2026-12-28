package com.crime_report.modules.reportCase;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import com.crime_report.modules.auth.domain.CitizenContactProfile;
import com.crime_report.modules.reportCase.lifecycle.AddCaseStaffCommand;
import com.crime_report.modules.reportCase.lifecycle.AddCaseStaffHandler;
import com.crime_report.modules.reportCase.lifecycle.AssignCaseCommand;
import com.crime_report.modules.reportCase.lifecycle.AssignCaseHandler;
import com.crime_report.modules.reportCase.lifecycle.ChangeCaseStatusCommand;
import com.crime_report.modules.reportCase.lifecycle.ChangeCaseStatusHandler;
import com.crime_report.modules.reportCase.lifecycle.ClaimCaseCommand;
import com.crime_report.modules.reportCase.lifecycle.ClaimCaseHandler;
import com.crime_report.modules.reportCase.closure.CloseCaseCommand;
import com.crime_report.modules.reportCase.closure.CloseCaseHandler;
import com.crime_report.modules.reportCase.reporter.DecryptReporterIdentityCommand;
import com.crime_report.modules.reportCase.reporter.DecryptReporterIdentityHandler;
import com.crime_report.modules.reportCase.closure.InitiateClosureAttachmentHandler;
import com.crime_report.modules.reportCase.routing.InitiateInvestigationHandoffCommand;
import com.crime_report.modules.reportCase.routing.InitiateInvestigationHandoffHandler;
import com.crime_report.modules.reportCase.closure.ReopenCaseCommand;
import com.crime_report.modules.reportCase.closure.ReopenCaseHandler;
import com.crime_report.modules.reportCase.lifecycle.RemoveCaseStaffCommand;
import com.crime_report.modules.reportCase.lifecycle.RemoveCaseStaffHandler;
import com.crime_report.modules.reportCase.lifecycle.GetInternalReportCaseDetailQueryHandler;
import com.crime_report.modules.reportCase.lifecycle.GetInternalReportCasesQueryHandler;
import com.crime_report.modules.reportCase.routing.GetInvestigationTargetUnitsQueryHandler;
import com.crime_report.modules.reportCase.lifecycle.InternalReportCaseListFilterValidator;
import com.crime_report.modules.reportCase.lifecycle.AddCaseStaffRequest;
import com.crime_report.modules.reportCase.lifecycle.AssignCaseRequest;
import com.crime_report.modules.reportCase.lifecycle.ChangeCaseStatusRequest;
import com.crime_report.modules.reportCase.closure.CloseCaseRequest;
import com.crime_report.modules.reportCase.reporter.DecryptReporterIdentityRequest;
import com.crime_report.modules.reportCase.routing.InitiateCaseRoutingResponse;
import com.crime_report.modules.reportCase.closure.InitiateClosureAttachmentRequest;
import com.crime_report.modules.reportCase.closure.InitiateClosureAttachmentResponse;
import com.crime_report.modules.reportCase.routing.InitiateInvestigationHandoffRequest;
import com.crime_report.modules.reportCase.lifecycle.InternalReportCaseDetailResponse;
import com.crime_report.modules.reportCase.lifecycle.InternalReportCaseSummaryResponse;
import com.crime_report.modules.reportCase.routing.InvestigationTargetUnitResponse;
import com.crime_report.modules.reportCase.closure.ReopenCaseRequest;
import com.crime_report.modules.reportCase.reporter.ReporterContactResponse;
import com.crime_report.shared.pagination.PageResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

/**
 * HTTP gate: {@code SecurityConfig} requires internal roles for {@code /api/internal/**}.
 * Fine-grained {@code @PreAuthorize} is enforced on handlers; documented per endpoint below.
 */
@RestController
@RequestMapping("/api/internal/report-cases")
public class InternalReportCaseController {

	private final InternalReportCaseListFilterValidator filterValidator;
	private final GetInternalReportCasesQueryHandler listHandler;
	private final GetInternalReportCaseDetailQueryHandler detailHandler;
	private final AssignCaseHandler assignHandler;
	private final ChangeCaseStatusHandler changeStatusHandler;
	private final ClaimCaseHandler claimCaseHandler;
	private final AddCaseStaffHandler addCaseStaffHandler;
	private final RemoveCaseStaffHandler removeCaseStaffHandler;
	private final DecryptReporterIdentityHandler decryptReporterIdentityHandler;
	private final GetInvestigationTargetUnitsQueryHandler investigationTargetUnitsHandler;
	private final InitiateInvestigationHandoffHandler initiateInvestigationHandoffHandler;
	private final CloseCaseHandler closeCaseHandler;
	private final ReopenCaseHandler reopenCaseHandler;
	private final InitiateClosureAttachmentHandler initiateClosureAttachmentHandler;

	public InternalReportCaseController(
			InternalReportCaseListFilterValidator filterValidator,
			GetInternalReportCasesQueryHandler listHandler,
			GetInternalReportCaseDetailQueryHandler detailHandler,
			AssignCaseHandler assignHandler,
			ChangeCaseStatusHandler changeStatusHandler,
			ClaimCaseHandler claimCaseHandler,
			AddCaseStaffHandler addCaseStaffHandler,
			RemoveCaseStaffHandler removeCaseStaffHandler,
			DecryptReporterIdentityHandler decryptReporterIdentityHandler,
			GetInvestigationTargetUnitsQueryHandler investigationTargetUnitsHandler,
			InitiateInvestigationHandoffHandler initiateInvestigationHandoffHandler,
			CloseCaseHandler closeCaseHandler,
			ReopenCaseHandler reopenCaseHandler,
			InitiateClosureAttachmentHandler initiateClosureAttachmentHandler) {
		this.filterValidator = filterValidator;
		this.listHandler = listHandler;
		this.detailHandler = detailHandler;
		this.assignHandler = assignHandler;
		this.changeStatusHandler = changeStatusHandler;
		this.claimCaseHandler = claimCaseHandler;
		this.addCaseStaffHandler = addCaseStaffHandler;
		this.removeCaseStaffHandler = removeCaseStaffHandler;
		this.decryptReporterIdentityHandler = decryptReporterIdentityHandler;
		this.investigationTargetUnitsHandler = investigationTargetUnitsHandler;
		this.initiateInvestigationHandoffHandler = initiateInvestigationHandoffHandler;
		this.closeCaseHandler = closeCaseHandler;
		this.reopenCaseHandler = reopenCaseHandler;
		this.initiateClosureAttachmentHandler = initiateClosureAttachmentHandler;
	}

	/** PreAuthorize (handler): {@code hasAuthority('report_case:read')} — {@link GetInternalReportCasesQueryHandler} */
	@GetMapping
	public PageResponse<InternalReportCaseSummaryResponse> list(
			@RequestParam(defaultValue = "0") int page,
			@RequestParam(defaultValue = "20") int size,
			@RequestParam(required = false) String sortKey,
			@RequestParam(defaultValue = "desc") String sortDirection,
			@RequestParam(required = false) String status,
			@RequestParam(required = false) String urgencyLevel,
			@RequestParam(required = false) String categoryCode,
			@RequestParam(required = false) String provinceCode,
			@RequestParam(required = false) String wardCode,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant reportedFrom,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant reportedTo,
			@RequestParam(required = false) Boolean assignedToMe,
			@RequestParam(required = false) String search,
			@RequestParam(required = false) Boolean unitQueue,
			@RequestParam(required = false) String queuePhase) {
		var query = filterValidator.validateAndBuild(
				page, size, sortKey, sortDirection, status, urgencyLevel, categoryCode, provinceCode, wardCode,
				reportedFrom, reportedTo, assignedToMe, search, unitQueue, queuePhase);
		return listHandler.handle(query);
	}

	/** PreAuthorize (handler): {@code hasAuthority('report_case:read')} — {@link GetInternalReportCaseDetailQueryHandler} */
	@GetMapping("/{caseId}")
	public InternalReportCaseDetailResponse detail(@PathVariable UUID caseId) {
		return detailHandler.handle(caseId);
	}

	/** PreAuthorize (handler): {@code hasAuthority('report_case:read')} — {@link GetInvestigationTargetUnitsQueryHandler} */
	@GetMapping("/{caseId}/investigation-target-units")
	public List<InvestigationTargetUnitResponse> investigationTargetUnits(@PathVariable UUID caseId) {
		return investigationTargetUnitsHandler.handle(caseId);
	}

	/** PreAuthorize (handler): {@code hasAuthority('report_case:change_status')} — {@link InitiateInvestigationHandoffHandler} */
	@PostMapping("/{caseId}/investigation-handoff-requests")
	@org.springframework.web.bind.annotation.ResponseStatus(org.springframework.http.HttpStatus.CREATED)
	public InitiateCaseRoutingResponse initiateInvestigationHandoff(
			@PathVariable UUID caseId,
			@Valid @RequestBody InitiateInvestigationHandoffRequest request) {
		UUID routingRequestId = initiateInvestigationHandoffHandler.handle(new InitiateInvestigationHandoffCommand(
				caseId,
				request.targetUnitId(),
				request.reason(),
				request.version()));
		return new InitiateCaseRoutingResponse(routingRequestId);
	}

	/** PreAuthorize (handler): {@code hasAuthority('report_case:assign')} — {@link AssignCaseHandler} */
	@PatchMapping("/{caseId}/assignment")
	public void assign(@PathVariable UUID caseId, @Valid @RequestBody AssignCaseRequest request) {
		assignHandler.handle(new AssignCaseCommand(
				caseId, request.assignedOfficerId(), request.version()));
	}

	/** PreAuthorize (handler): {@code hasAuthority('report_case:change_status')} — {@link ClaimCaseHandler} */
	@PostMapping("/{caseId}/claim")
	public InternalReportCaseDetailResponse claim(@PathVariable UUID caseId) {
		return claimCaseHandler.handle(new ClaimCaseCommand(caseId));
	}

	/** PreAuthorize (handler): {@code hasAuthority('report_case:assign')} — {@link AddCaseStaffHandler} */
	@PostMapping("/{caseId}/staff")
	public InternalReportCaseDetailResponse addStaff(
			@PathVariable UUID caseId,
			@Valid @RequestBody AddCaseStaffRequest request) {
		return addCaseStaffHandler.handle(new AddCaseStaffCommand(
				caseId, request.userId(), request.assignmentRole()));
	}

	/** PreAuthorize (handler): {@code hasAuthority('report_case:assign')} — {@link RemoveCaseStaffHandler} */
	@DeleteMapping("/{caseId}/staff/{userId}")
	public void removeStaff(@PathVariable UUID caseId, @PathVariable UUID userId) {
		removeCaseStaffHandler.handle(new RemoveCaseStaffCommand(caseId, userId));
	}

	/** PreAuthorize (handler): {@code hasAuthority('report_case:change_status')} — {@link CloseCaseHandler} */
	@PostMapping("/{caseId}/close")
	public void close(@PathVariable UUID caseId, @Valid @RequestBody CloseCaseRequest request) {
		closeCaseHandler.handle(new CloseCaseCommand(
				caseId,
				request.toStatus(),
				request.version(),
				request.description(),
				request.attachmentId(),
				request.lockToken()));
	}

	/** PreAuthorize (handler): {@code hasAuthority('report_case:change_status')} — {@link ReopenCaseHandler} */
	@PostMapping("/{caseId}/reopen")
	public void reopen(@PathVariable UUID caseId, @Valid @RequestBody ReopenCaseRequest request) {
		reopenCaseHandler.handle(new ReopenCaseCommand(caseId, request.version(), request.lockToken()));
	}

	/** PreAuthorize (handler): {@code hasAuthority('report_case:change_status')} — {@link InitiateClosureAttachmentHandler} */
	@PostMapping("/{caseId}/closure-attachments/initiate")
	@org.springframework.web.bind.annotation.ResponseStatus(org.springframework.http.HttpStatus.CREATED)
	public InitiateClosureAttachmentResponse initiateClosureAttachment(
			@PathVariable UUID caseId,
			@Valid @RequestBody InitiateClosureAttachmentRequest request) {
		return initiateClosureAttachmentHandler.handle(caseId, request);
	}

	/** PreAuthorize (handler): {@code hasAuthority('report_case:change_status')} — {@link ChangeCaseStatusHandler} */
	@PatchMapping("/{caseId}/status")
	public void changeStatus(@PathVariable UUID caseId, @RequestBody ChangeCaseStatusRequest request) {
		changeStatusHandler.handle(new ChangeCaseStatusCommand(
				caseId, request.toStatus(), request.reason(), request.version(), request.lockToken(),
				request.handlingUnitId()));
	}

	/**
	 * Audited reporter-identity decrypt (FR-19; UI hidden in MVP). Every attempt is logged.
	 * PreAuthorize (handler): {@code hasAuthority('reporter_identity:decrypt')} — {@link DecryptReporterIdentityHandler}
	 */
	@PostMapping("/{caseId}/reporter-identity/decrypt")
	public ReporterContactResponse decryptReporterIdentity(
			@PathVariable UUID caseId,
			@Valid @RequestBody DecryptReporterIdentityRequest request,
			HttpServletRequest httpRequest) {
		CitizenContactProfile contact = decryptReporterIdentityHandler.handle(
				new DecryptReporterIdentityCommand(caseId, request.reason(), resolveClientIp(httpRequest)));
		return new ReporterContactResponse(
				contact.fullName(), contact.phoneNumber(), contact.email(), contact.address());
	}

	/** First hop of {@code X-Forwarded-For} when present (proxy-aware), else the socket address. */
	private static String resolveClientIp(HttpServletRequest request) {
		String forwarded = request.getHeader("X-Forwarded-For");
		if (forwarded != null && !forwarded.isBlank()) {
			return forwarded.split(",")[0].trim();
		}
		return request.getRemoteAddr();
	}
}
