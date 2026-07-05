package com.crime_report.modules.reportCase.business.query;

import com.crime_report.modules.auth.service.CurrentUserService;
import com.crime_report.modules.reportCase.docEntities.repository.CaseNoteJdbcRepository;
import com.crime_report.modules.reportCase.docEntities.repository.CaseNoteVersionJdbcRepository;
import com.crime_report.modules.reportCase.service.CaseNotePolicy;
import com.crime_report.modules.reportCase.service.CaseNoteResponseMapper;
import com.crime_report.modules.reportCase.webModels.CaseNoteVersionResponse;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class GetCaseNoteVersionsQueryHandler {

	private final CurrentUserService currentUserService;
	private final CaseNotePolicy caseNotePolicy;
	private final CaseNoteJdbcRepository noteRepository;
	private final CaseNoteVersionJdbcRepository versionRepository;
	private final CaseNoteResponseMapper responseMapper;

	public GetCaseNoteVersionsQueryHandler(
			CurrentUserService currentUserService,
			CaseNotePolicy caseNotePolicy,
			CaseNoteJdbcRepository noteRepository,
			CaseNoteVersionJdbcRepository versionRepository,
			CaseNoteResponseMapper responseMapper) {
		this.currentUserService = currentUserService;
		this.caseNotePolicy = caseNotePolicy;
		this.noteRepository = noteRepository;
		this.versionRepository = versionRepository;
		this.responseMapper = responseMapper;
	}

	@Transactional(readOnly = true)
	@PreAuthorize("hasAuthority('report_case:read')")
	public List<CaseNoteVersionResponse> handle(UUID caseId, UUID noteId) {
		var user = currentUserService.requireCurrentUser();
		caseNotePolicy.requireReadCase(user, caseId);
		noteRepository.requireByIdAndCaseId(noteId, caseId);
		return versionRepository.listVersionDetailsByNoteId(noteId).stream()
				.map(responseMapper::toVersion)
				.toList();
	}
}
