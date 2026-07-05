package com.crime_report.modules.reportCase.business.command;

import com.crime_report.modules.auth.service.CurrentUserService;
import com.crime_report.modules.reportCase.docEntities.repository.CaseNoteJdbcRepository;
import com.crime_report.modules.reportCase.docEntities.repository.CaseNoteVersionJdbcRepository;
import com.crime_report.modules.reportCase.service.CaseNotePolicy;
import com.crime_report.modules.reportCase.service.CaseNoteResponseMapper;
import com.crime_report.modules.reportCase.service.NoteHtmlSanitizer;
import com.crime_report.modules.reportCase.webModels.CaseNoteSummaryResponse;
import com.crime_report.shared.exception.Errors;
import com.crime_report.shared.exception.ReportCaseErrors;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

@Service
public class CreateCaseNoteHandler {

	private final CurrentUserService currentUserService;
	private final CaseNotePolicy caseNotePolicy;
	private final CaseNoteJdbcRepository noteRepository;
	private final CaseNoteVersionJdbcRepository versionRepository;
	private final NoteHtmlSanitizer htmlSanitizer;
	private final CaseNoteResponseMapper responseMapper;

	public CreateCaseNoteHandler(
			CurrentUserService currentUserService,
			CaseNotePolicy caseNotePolicy,
			CaseNoteJdbcRepository noteRepository,
			CaseNoteVersionJdbcRepository versionRepository,
			NoteHtmlSanitizer htmlSanitizer,
			CaseNoteResponseMapper responseMapper) {
		this.currentUserService = currentUserService;
		this.caseNotePolicy = caseNotePolicy;
		this.noteRepository = noteRepository;
		this.versionRepository = versionRepository;
		this.htmlSanitizer = htmlSanitizer;
		this.responseMapper = responseMapper;
	}

	@Transactional
	@PreAuthorize("hasAuthority('report_case:change_status')")
	public CaseNoteSummaryResponse handle(CreateCaseNoteCommand command) {
		var user = currentUserService.requireCurrentUser();
		caseNotePolicy.requireMutateCase(user, command.caseId());

		String bodyHtml = requireSanitizedBody(command.bodyHtml());
		Instant occurredAt = Instant.now();
		UUID noteId = UUID.randomUUID();
		noteRepository.insert(noteId, command.caseId(), user.id(), occurredAt);
		versionRepository.insert(UUID.randomUUID(), noteId, 1, bodyHtml, user.id(), occurredAt);

		var rows = versionRepository.listCurrentByCaseId(command.caseId());
		return rows.stream()
				.filter(row -> row.noteId().equals(noteId))
				.findFirst()
				.map(responseMapper::toSummary)
				.orElseThrow(() -> Errors.notFound(ReportCaseErrors.CASE_NOTE_NOT_FOUND));
	}

	private String requireSanitizedBody(String raw) {
		String sanitized = htmlSanitizer.sanitize(raw);
		if (!htmlSanitizer.hasVisibleText(sanitized)) {
			throw Errors.badRequest(ReportCaseErrors.CASE_NOTE_BODY_EMPTY);
		}
		return sanitized;
	}
}
