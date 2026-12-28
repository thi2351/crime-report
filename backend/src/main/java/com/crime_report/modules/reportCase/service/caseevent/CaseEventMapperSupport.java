package com.crime_report.modules.reportCase.service.caseevent;

import com.crime_report.modules.reportCase.domain.CaseActivityActorKind;
import com.crime_report.modules.reportCase.domain.CaseEvent;
import com.crime_report.modules.reportCase.domain.InternalCaseStatus;
import com.crime_report.modules.reportCase.domain.RoutingType;
import com.crime_report.modules.reportCase.service.CaseActivityPayloadMapper;
import com.crime_report.modules.reportCase.webModels.CaseEventView;

import java.util.List;
import java.util.Map;

final class CaseEventMapperSupport {

	private CaseEventMapperSupport() {
	}

	static Map<String, Object> payload(CaseEvent event) {
		return CaseActivityPayloadMapper.parsePayload(event.payloadJson());
	}

	static CaseEventView baseView(
			CaseEvent event,
			String title,
			String description,
			String icon,
			List<CaseEventView.DetailItem> details) {
		return new CaseEventView(
				event.id(),
				event.caseId(),
				event.eventType().name(),
				title,
				description,
				event.actorLabel(),
				actorRoleLabel(event),
				event.createdAt(),
				icon,
				event.severity().name(),
				details,
				null,
				null);
	}

	static String actorRoleLabel(CaseEvent event) {
		return actorRoleLabel(event.actorKind());
	}

	static String actorRoleLabel(CaseActivityActorKind actorKind) {
		return switch (actorKind) {
			case CITIZEN -> "Người báo tin";
			case OFFICER -> "Cán bộ";
			case SYSTEM -> "Hệ thống";
		};
	}

	static String statusLabel(String statusName) {
		if (statusName == null || statusName.isBlank()) {
			return statusName;
		}
		try {
			return statusLabel(InternalCaseStatus.valueOf(statusName));
		} catch (IllegalArgumentException ex) {
			return statusName;
		}
	}

	static String statusLabel(InternalCaseStatus status) {
		return switch (status) {
			case NEW -> "Mới";
			case VERIFYING -> "Đang xác minh";
			case WAITING_FOR_TRANSFER -> "Chờ chuyển";
			case TRANSFERRED_TO_INVESTIGATION -> "Đã chuyển điều tra";
			case RESOLVED -> "Đã xử lý";
			case SPAM -> "Tin rác";
		};
	}

	static String routingVerb(String routingTypeName) {
		if (RoutingType.ESCALATE.name().equals(routingTypeName)) {
			return "chuyển cấp";
		}
		return "chuyển đơn vị";
	}

	static String stringValue(Map<String, Object> payload, String key) {
		Object value = payload.get(key);
		return value instanceof String text && !text.isBlank() ? text : null;
	}

	static CaseEventView.DetailItem detail(String label, Object value) {
		if (value == null) {
			return null;
		}
		if (value instanceof String text && text.isBlank()) {
			return null;
		}
		return new CaseEventView.DetailItem(label, value);
	}

	static List<CaseEventView.DetailItem> details(CaseEventView.DetailItem... items) {
		return java.util.Arrays.stream(items).filter(java.util.Objects::nonNull).toList();
	}
}
