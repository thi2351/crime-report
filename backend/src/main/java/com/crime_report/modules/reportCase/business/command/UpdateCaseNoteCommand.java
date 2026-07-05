package com.crime_report.modules.reportCase.business.command;

import java.util.UUID;

public record UpdateCaseNoteCommand(UUID caseId, UUID noteId, String bodyHtml) {
}
