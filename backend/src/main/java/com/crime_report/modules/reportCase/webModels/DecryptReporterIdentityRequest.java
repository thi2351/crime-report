package com.crime_report.modules.reportCase.webModels;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Body for the audited reporter-identity decrypt; {@code reason} is required so the audit is meaningful. */
public record DecryptReporterIdentityRequest(
		@NotBlank @Size(max = 500) String reason) {
}
