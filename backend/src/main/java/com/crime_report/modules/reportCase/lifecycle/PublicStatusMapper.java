package com.crime_report.modules.reportCase.lifecycle;

public final class PublicStatusMapper {

	private PublicStatusMapper() {
	}

	public static PublicCaseStatus toPublic(InternalCaseStatus internal) {
		return switch (internal) {
			case NEW -> PublicCaseStatus.RECEIVED;
			case VERIFYING, WAITING_FOR_TRANSFER -> PublicCaseStatus.UNDER_REVIEW;
			case TRANSFERRED_TO_INVESTIGATION -> PublicCaseStatus.IN_PROGRESS;
			case RESOLVED -> PublicCaseStatus.COMPLETED;
			case SPAM -> PublicCaseStatus.REJECTED;
		};
	}

	public static java.util.List<String> internalStatusNames(PublicCaseStatus publicStatus) {
		if (publicStatus == null) {
			return java.util.List.of();
		}
		return internalStatuses(publicStatus).stream().map(Enum::name).toList();
	}

	public static java.util.Set<InternalCaseStatus> internalStatuses(PublicCaseStatus publicStatus) {
		return switch (publicStatus) {
			case RECEIVED -> java.util.EnumSet.of(InternalCaseStatus.NEW);
			case UNDER_REVIEW -> java.util.EnumSet.of(
					InternalCaseStatus.VERIFYING, InternalCaseStatus.WAITING_FOR_TRANSFER);
			case IN_PROGRESS -> java.util.EnumSet.of(InternalCaseStatus.TRANSFERRED_TO_INVESTIGATION);
			case COMPLETED -> java.util.EnumSet.of(InternalCaseStatus.RESOLVED);
			case REJECTED -> java.util.EnumSet.of(InternalCaseStatus.SPAM);
		};
	}

	public static String publicMessage(PublicCaseStatus status) {
		return switch (status) {
			case RECEIVED -> "Your report has been received.";
			case UNDER_REVIEW -> "Your report is being reviewed.";
			case IN_PROGRESS -> "Your report has been transferred for further handling.";
			case COMPLETED -> "Your report has been handled.";
			case REJECTED -> "Your report is invalid or rejected.";
		};
	}
}
