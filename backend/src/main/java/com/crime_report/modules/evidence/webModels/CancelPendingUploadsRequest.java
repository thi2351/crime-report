package com.crime_report.modules.evidence.webModels;

import com.crime_report.modules.evidence.business.command.CancelPendingUploadsCommand;
import jakarta.validation.constraints.NotNull;

import java.util.List;
import java.util.UUID;

public record CancelPendingUploadsRequest(@NotNull UUID caseId, List<String> friendlyEvidenceIds) {

	public CancelPendingUploadsCommand toCommand() {
		return new CancelPendingUploadsCommand(caseId, friendlyEvidenceIds);
	}
}
