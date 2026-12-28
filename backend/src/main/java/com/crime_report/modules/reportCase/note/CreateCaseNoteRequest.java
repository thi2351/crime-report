package com.crime_report.modules.reportCase.note;

import jakarta.validation.constraints.NotBlank;

public record CreateCaseNoteRequest(@NotBlank String bodyHtml) {
}
