package com.crime_report.modules.reportCase.service;

import com.crime_report.modules.reportCase.domain.CaseActivitySubjectType;
import com.crime_report.modules.reportCase.domain.CaseActivityVisibility;
import com.crime_report.modules.reportCase.domain.InternalCaseStatus;
import com.crime_report.modules.reportCase.domain.PublicCaseStatus;
import com.crime_report.modules.reportCase.domain.PublicStatusMapper;
import com.crime_report.modules.reportCase.domain.RoutingType;

final class CaseActivitySummaryBuilder {

	private CaseActivitySummaryBuilder() {
	}

	static String caseSubmitted() {
		return "Gửi tin báo";
	}

	static String statusChanged(InternalCaseStatus from, InternalCaseStatus to) {
		if (from == null) {
			return "Trạng thái: " + statusLabel(to);
		}
		return "Đổi trạng thái: " + statusLabel(from) + " → " + statusLabel(to);
	}

	static String caseOpened(String actorLabel) {
		return actorLabel + " mở hồ sơ — chuyển sang Đang xác minh";
	}

	static String officerAssigned(String officerUsername, String unitName) {
		if (unitName != null && !unitName.isBlank()) {
			return "Phân công cho " + officerUsername + " tại " + unitName;
		}
		return "Phân công cho " + officerUsername;
	}

	static String routingRequested(
			String actorLabel, RoutingType routingType, String fromUnitName, String toUnitName) {
		String target = blankToDefault(toUnitName, "đơn vị đích");
		if (fromUnitName != null && !fromUnitName.isBlank()) {
			return actorLabel + " yêu cầu "
					+ routingVerb(routingType) + " từ " + fromUnitName + " → " + target;
		}
		return actorLabel + " yêu cầu " + routingVerb(routingType) + " → " + target;
	}

	static String routingAccepted(
			String actorLabel, RoutingType routingType, String toUnitName, String targetOfficerUsername) {
		String target = blankToDefault(toUnitName, "đơn vị đích");
		String base = actorLabel + " chấp nhận " + routingVerb(routingType) + " → " + target;
		if (targetOfficerUsername != null && !targetOfficerUsername.isBlank()) {
			return base + ", phân công " + targetOfficerUsername;
		}
		return base;
	}

	static String routingRejected(
			String actorLabel, RoutingType routingType, String fromUnitName, String toUnitName) {
		String target = blankToDefault(toUnitName, "đơn vị đích");
		if (fromUnitName != null && !fromUnitName.isBlank()) {
			return actorLabel + " từ chối " + routingVerb(routingType)
					+ " từ " + fromUnitName + " → " + target;
		}
		return actorLabel + " từ chối " + routingVerb(routingType) + " → " + target;
	}

	static String investigationHandoff(String actorLabel, String unitName, String targetOfficerUsername) {
		String base = actorLabel + " chuyển sang điều tra";
		if (unitName != null && !unitName.isBlank()) {
			base += " → " + unitName;
		}
		if (targetOfficerUsername != null && !targetOfficerUsername.isBlank()) {
			base += ", phân công " + targetOfficerUsername;
		}
		return base;
	}

	static String evidenceUploaded(String actorLabel, String fileName) {
		return actorLabel + " tải lên bằng chứng: " + blankToDefault(fileName, "tệp");
	}

	static String fieldUpdated(String actorLabel, CaseActivitySubjectType subjectType) {
		return actorLabel + " cập nhật " + subjectLabel(subjectType);
	}

	private static String subjectLabel(CaseActivitySubjectType subjectType) {
		return switch (subjectType) {
			case EVIDENCE -> "bằng chứng";
			case DESCRIPTION -> "mô tả";
			case LOCATION -> "địa điểm";
		};
	}

	static CaseActivityVisibility visibilityForStatusChange(InternalCaseStatus from, InternalCaseStatus to) {
		if (from == null && to == InternalCaseStatus.NEW) {
			return CaseActivityVisibility.PUBLIC;
		}
		if (from == null) {
			return CaseActivityVisibility.PUBLIC;
		}
		if (from == InternalCaseStatus.VERIFYING && to == InternalCaseStatus.WAITING_FOR_TRANSFER) {
			return CaseActivityVisibility.INTERNAL;
		}
		if (from == InternalCaseStatus.WAITING_FOR_TRANSFER && to == InternalCaseStatus.VERIFYING) {
			return CaseActivityVisibility.INTERNAL;
		}
		PublicCaseStatus publicFrom = PublicStatusMapper.toPublic(from);
		PublicCaseStatus publicTo = PublicStatusMapper.toPublic(to);
		return publicFrom == publicTo
				? CaseActivityVisibility.INTERNAL
				: CaseActivityVisibility.PUBLIC;
	}

	private static String routingVerb(RoutingType routingType) {
		return routingType == RoutingType.ESCALATE ? "chuyển cấp" : "chuyển đơn vị";
	}

	private static String blankToDefault(String value, String defaultValue) {
		return value != null && !value.isBlank() ? value : defaultValue;
	}

	private static String statusLabel(InternalCaseStatus status) {
		return switch (status) {
			case NEW -> "Mới";
			case VERIFYING -> "Đang xác minh";
			case WAITING_FOR_TRANSFER -> "Chờ chuyển";
			case TRANSFERRED_TO_INVESTIGATION -> "Đã chuyển điều tra";
			case RESOLVED -> "Đã xử lý";
			case SPAM -> "Tin rác";
		};
	}
}
