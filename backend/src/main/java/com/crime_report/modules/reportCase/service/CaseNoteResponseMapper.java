package com.crime_report.modules.reportCase.service;

import com.crime_report.modules.reportCase.domain.CaseNoteWithCurrentVersionRow;
import com.crime_report.modules.reportCase.docEntities.repository.CaseNoteVersionJdbcRepository;
import com.crime_report.modules.reportCase.webModels.CaseNoteSummaryResponse;
import com.crime_report.modules.reportCase.webModels.CaseNoteVersionResponse;
import org.springframework.stereotype.Component;

@Component
public class CaseNoteResponseMapper {

	public CaseNoteSummaryResponse toSummary(CaseNoteWithCurrentVersionRow row) {
		return new CaseNoteSummaryResponse(
				row.noteId(),
				row.caseId(),
				row.currentVersion(),
				row.bodyHtml(),
				row.editedByUsername(),
				row.editedAt(),
				row.createdAt());
	}

	public CaseNoteVersionResponse toVersion(CaseNoteVersionJdbcRepository.CaseNoteVersionDetailRow row) {
		return new CaseNoteVersionResponse(
				row.version(),
				row.bodyHtml(),
				row.editedBy(),
				row.editedByUsername(),
				row.editedAt());
	}
}
