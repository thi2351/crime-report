package com.crime_report.modules.reportCase.lifecycle;

import java.util.EnumSet;
import java.util.Map;
import java.util.Set;
import com.crime_report.shared.exception.Errors;
import com.crime_report.shared.exception.ReportCaseErrors;

public final class CaseStatusTransition {

	private static final Map<InternalCaseStatus, Set<InternalCaseStatus>> ALLOWED = Map.of(
			InternalCaseStatus.NEW, EnumSet.of(InternalCaseStatus.VERIFYING, InternalCaseStatus.SPAM),
			InternalCaseStatus.VERIFYING, EnumSet.of(
					InternalCaseStatus.TRANSFERRED_TO_INVESTIGATION,
					InternalCaseStatus.RESOLVED,
					InternalCaseStatus.SPAM),
			InternalCaseStatus.WAITING_FOR_TRANSFER, EnumSet.of(
					InternalCaseStatus.RESOLVED),
			InternalCaseStatus.TRANSFERRED_TO_INVESTIGATION, EnumSet.of(
					InternalCaseStatus.RESOLVED,
					InternalCaseStatus.SPAM));

	private CaseStatusTransition() {
	}

	public static void validate(InternalCaseStatus from, InternalCaseStatus to) {
		if (from == to) {
			return;
		}
		Set<InternalCaseStatus> targets = ALLOWED.get(from);
		if (targets == null || !targets.contains(to)) {
			throw new IllegalStateException("Invalid transition: " + from + " -> " + to);
		}
	}

	public static void validateOrBadRequest(InternalCaseStatus from, InternalCaseStatus to) {
		try {
			validate(from, to);
		}
		catch (IllegalStateException ex) {
			throw Errors.badRequest(ReportCaseErrors.INVALID_STATUS_TRANSITION);
		}
	}
}
