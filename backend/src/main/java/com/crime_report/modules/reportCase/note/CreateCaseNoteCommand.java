package com.crime_report.modules.reportCase.note;

import java.util.UUID;

public record CreateCaseNoteCommand(UUID caseId, String bodyHtml) {
}
