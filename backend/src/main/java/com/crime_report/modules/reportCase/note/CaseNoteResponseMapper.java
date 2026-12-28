package com.crime_report.modules.reportCase.note;

import com.crime_report.modules.reportCase.note.CaseNoteWithCurrentVersionRow;
import com.crime_report.modules.reportCase.note.CaseNoteVersionJdbcRepository;
import com.crime_report.modules.reportCase.note.CaseNoteSummaryResponse;
import com.crime_report.modules.reportCase.note.CaseNoteVersionResponse;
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
