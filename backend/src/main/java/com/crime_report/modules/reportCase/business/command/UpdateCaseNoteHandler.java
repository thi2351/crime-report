package com.crime_report.modules.reportCase.business.command;

import com.crime_report.modules.auth.service.CurrentUserService;
import com.crime_report.modules.reportCase.docEntities.repository.CaseNoteJdbcRepository;
import com.crime_report.modules.reportCase.docEntities.repository.CaseNoteVersionJdbcRepository;
import com.crime_report.modules.reportCase.service.CaseActivityRecorder;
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
public class UpdateCaseNoteHandler {

	private final CurrentUserService currentUserService;
	private final CaseNotePolicy caseNotePolicy;
	private final CaseNoteJdbcRepository noteRepository;
	private final CaseNoteVersionJdbcRepository versionRepository;
	private final NoteHtmlSanitizer htmlSanitizer;
	private final CaseActivityRecorder activityRecorder;
	private final CaseNoteResponseMapper responseMapper;

	public UpdateCaseNoteHandler(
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
	@PreAuthorize("hasAuthority('report_case:change_status')")
	public CaseNoteSummaryResponse handle(UpdateCaseNoteCommand command) {
		var user = currentUserService.requireCurrentUser();
		caseNotePolicy.requireMutateCase(user, command.caseId());
		noteRepository.lockForUpdate(command.noteId(), command.caseId());

		String bodyHtml = requireSanitizedBody(command.bodyHtml());
		int fromVersion = versionRepository.findMaxVersion(command.noteId());
		var currentVersion = versionRepository.findByNoteIdAndVersion(command.noteId(), fromVersion);
		if (currentVersion.isPresent() && currentVersion.get().bodyHtml().equals(bodyHtml)) {
			return versionRepository.listCurrentByCaseId(command.caseId()).stream()
					.filter(row -> row.noteId().equals(command.noteId()))
					.findFirst()
					.map(responseMapper::toSummary)
					.orElseThrow(() -> Errors.notFound(ReportCaseErrors.CASE_NOTE_NOT_FOUND));
		}

		int toVersion = fromVersion + 1;
		Instant occurredAt = Instant.now();

		versionRepository.insert(
				UUID.randomUUID(), command.noteId(), toVersion, bodyHtml, user.id(), occurredAt);
		activityRecorder.recordNoteUpdated(
				command.caseId(), user, command.noteId(), fromVersion, toVersion, occurredAt);

		return versionRepository.listCurrentByCaseId(command.caseId()).stream()
				.filter(row -> row.noteId().equals(command.noteId()))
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
