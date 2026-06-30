package com.crime_report.modules.reportCase.business.query;

import com.crime_report.modules.auth.service.CurrentUserService;
import com.crime_report.modules.reportCase.docEntities.repository.CaseNoteVersionJdbcRepository;
import com.crime_report.modules.reportCase.service.CaseNotePolicy;
import com.crime_report.modules.reportCase.service.CaseNoteResponseMapper;
import com.crime_report.modules.reportCase.webModels.CaseNoteSummaryResponse;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class ListCaseNotesQueryHandler {

	private final CurrentUserService currentUserService;
	private final CaseNotePolicy caseNotePolicy;
	private final CaseNoteVersionJdbcRepository versionRepository;
	private final CaseNoteResponseMapper responseMapper;

	public ListCaseNotesQueryHandler(
			CurrentUserService currentUserService,
			CaseNotePolicy caseNotePolicy,
			CaseNoteVersionJdbcRepository versionRepository,
			CaseNoteResponseMapper responseMapper) {
		this.currentUserService = currentUserService;
		this.caseNotePolicy = caseNotePolicy;
		this.versionRepository = versionRepository;
		this.responseMapper = responseMapper;
	}

	@Transactional(readOnly = true)
	@PreAuthorize("hasAuthority('report_case:read')")
	public List<CaseNoteSummaryResponse> handle(UUID caseId) {
		var user = currentUserService.requireCurrentUser();
		caseNotePolicy.requireReadCase(user, caseId);
		return versionRepository.listCurrentByCaseId(caseId).stream()
				.map(responseMapper::toSummary)
				.toList();
	}
}
