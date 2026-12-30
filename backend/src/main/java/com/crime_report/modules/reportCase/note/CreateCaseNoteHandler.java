package com.crime_report.modules.reportCase.note;

import com.crime_report.modules.auth.service.CurrentUserService;
import com.crime_report.modules.reportCase.activity.CaseActivityRecorder;
import com.crime_report.modules.reportCase.note.CaseNoteJdbcRepository;
import com.crime_report.modules.reportCase.note.CaseNoteVersionJdbcRepository;
import com.crime_report.modules.reportCase.note.CaseNotePolicy;
import com.crime_report.modules.reportCase.note.CaseNoteResponseMapper;
import com.crime_report.modules.reportCase.note.NoteHtmlSanitizer;
import com.crime_report.modules.reportCase.note.CaseNoteSummaryResponse;
import com.crime_report.shared.exception.Errors;
import com.crime_report.shared.exception.ReportCaseErrors;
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
	private final CaseActivityRecorder activityRecorder;
	private final CaseNoteResponseMapper responseMapper;

	public CreateCaseNoteHandler(
			CurrentUserService currentUserService,
			CaseNotePolicy caseNotePolicy,
			CaseNoteJdbcRepository noteRepository,
			CaseNoteVersionJdbcRepository versionRepository,
			NoteHtmlSanitizer htmlSanitizer,
			CaseActivityRecorder activityRecorder,
			CaseNoteResponseMapper responseMapper) {
		this.currentUserService = currentUserService;
		this.caseNotePolicy = caseNotePolicy;
		this.noteRepository = noteRepository;
		this.versionRepository = versionRepository;
		this.htmlSanitizer = htmlSanitizer;
		this.activityRecorder = activityRecorder;
		this.responseMapper = responseMapper;
	}

	@Transactional
	public CaseNoteSummaryResponse handle(CreateCaseNoteCommand command) {
		var user = currentUserService.requireCurrentUser();
		caseNotePolicy.requireMutateCase(user, command.caseId());

		String bodyHtml = requireSanitizedBody(command.bodyHtml());
		Instant occurredAt = Instant.now();
		UUID noteId = UUID.randomUUID();
		noteRepository.insert(noteId, command.caseId(), user.id(), occurredAt);
		versionRepository.insert(UUID.randomUUID(), noteId, 1, bodyHtml, user.id(), occurredAt);
		activityRecorder.recordNoteCreated(command.caseId(), user, noteId, occurredAt);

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
