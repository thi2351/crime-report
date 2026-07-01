package com.crime_report.modules.reportCase.webModels;

import com.crime_report.modules.reportCase.business.command.SubmitReportCaseCommand;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.NotNull;

import java.time.Instant;
import java.util.List;

public record SubmitReportCaseRequest(
		@NotBlank String categoryCode,
		@NotBlank String description,
		Instant occurredAt,
		@NotNull Double latitude,
		@NotNull Double longitude,
		@NotBlank String provinceCode,
		@NotBlank String wardCode,
		String addressText,
		@NotNull @Valid UrgencyAnswers urgencyAnswers,
		@Valid List<EvidenceFileMetadata> evidenceFiles,
		boolean anonymityAcknowledged) {

	public record UrgencyAnswers(
			boolean hasWeapon,
			boolean isHappeningNow,
			boolean hasInjuredPeople) {
	}

	public record EvidenceFileMetadata(
			@NotBlank String fileName,
			@NotBlank String mimeType,
			@Positive long fileSize) {
	}

	public SubmitReportCaseCommand toCommand(String subjectLookupKey) {
		List<SubmitReportCaseCommand.EvidenceFileMetadata> files = evidenceFiles == null
				? List.of()
				: evidenceFiles.stream()
						.map(f -> new SubmitReportCaseCommand.EvidenceFileMetadata(f.fileName(), f.mimeType(), f.fileSize()))
						.toList();

		return new SubmitReportCaseCommand(
				categoryCode,
				description,
				occurredAt,
				latitude,
				longitude,
				provinceCode,
				wardCode,
				addressText,
				new SubmitReportCaseCommand.UrgencyAnswers(
						urgencyAnswers.hasWeapon(), urgencyAnswers.isHappeningNow(), urgencyAnswers.hasInjuredPeople()),
				files,
				anonymityAcknowledged,
				subjectLookupKey);
	}
}
