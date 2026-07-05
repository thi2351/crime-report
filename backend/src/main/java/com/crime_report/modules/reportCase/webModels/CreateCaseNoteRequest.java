package com.crime_report.modules.reportCase.webModels;

import jakarta.validation.constraints.NotBlank;

public record CreateCaseNoteRequest(@NotBlank String bodyHtml) {
}
