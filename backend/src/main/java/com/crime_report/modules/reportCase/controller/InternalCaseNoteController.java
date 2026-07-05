package com.crime_report.modules.reportCase.controller;

import com.crime_report.modules.reportCase.business.command.CreateCaseNoteCommand;
import com.crime_report.modules.reportCase.business.command.CreateCaseNoteHandler;
import com.crime_report.modules.reportCase.business.command.UpdateCaseNoteCommand;
import com.crime_report.modules.reportCase.business.command.UpdateCaseNoteHandler;
import com.crime_report.modules.reportCase.business.query.GetCaseNoteVersionsQueryHandler;
import com.crime_report.modules.reportCase.business.query.ListCaseNotesQueryHandler;
import com.crime_report.modules.reportCase.webModels.CaseNoteSummaryResponse;
import com.crime_report.modules.reportCase.webModels.CaseNoteVersionResponse;
import com.crime_report.modules.reportCase.webModels.CreateCaseNoteRequest;
import com.crime_report.modules.reportCase.webModels.UpdateCaseNoteRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/internal/report-cases/{caseId}/notes")
public class InternalCaseNoteController {

	private final ListCaseNotesQueryHandler listHandler;
	private final CreateCaseNoteHandler createHandler;
	private final UpdateCaseNoteHandler updateHandler;
	private final GetCaseNoteVersionsQueryHandler versionsHandler;

	public InternalCaseNoteController(
			ListCaseNotesQueryHandler listHandler,
			CreateCaseNoteHandler createHandler,
			UpdateCaseNoteHandler updateHandler,
			GetCaseNoteVersionsQueryHandler versionsHandler) {
		this.listHandler = listHandler;
		this.createHandler = createHandler;
		this.updateHandler = updateHandler;
		this.versionsHandler = versionsHandler;
	}

	/** PreAuthorize (handler): {@code hasAuthority('report_case:read')} — {@link ListCaseNotesQueryHandler} */
	@GetMapping
	public List<CaseNoteSummaryResponse> list(@PathVariable UUID caseId) {
		return listHandler.handle(caseId);
	}

	/** PreAuthorize (handler): {@code hasAuthority('report_case:change_status')} + case staff — {@link CreateCaseNoteHandler} */
	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	public CaseNoteSummaryResponse create(
			@PathVariable UUID caseId,
			@Valid @RequestBody CreateCaseNoteRequest request) {
		return createHandler.handle(new CreateCaseNoteCommand(caseId, request.bodyHtml()));
	}

	/** PreAuthorize (handler): {@code hasAuthority('report_case:change_status')} + case staff — {@link UpdateCaseNoteHandler} */
	@PutMapping("/{noteId}")
	public CaseNoteSummaryResponse update(
			@PathVariable UUID caseId,
			@PathVariable UUID noteId,
			@Valid @RequestBody UpdateCaseNoteRequest request) {
		return updateHandler.handle(new UpdateCaseNoteCommand(caseId, noteId, request.bodyHtml()));
	}

	/** PreAuthorize (handler): {@code hasAuthority('report_case:read')} — {@link GetCaseNoteVersionsQueryHandler} */
	@GetMapping("/{noteId}/versions")
	public List<CaseNoteVersionResponse> versions(
			@PathVariable UUID caseId,
			@PathVariable UUID noteId) {
		return versionsHandler.handle(caseId, noteId);
	}
}
