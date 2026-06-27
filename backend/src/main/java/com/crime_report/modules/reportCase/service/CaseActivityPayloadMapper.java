package com.crime_report.modules.reportCase.service;

import com.crime_report.modules.reportCase.domain.CaseActivityDetailPattern;
import com.crime_report.modules.reportCase.domain.CaseActivityEventDetail;
import com.crime_report.modules.reportCase.domain.CaseActivitySubjectType;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

public final class CaseActivityPayloadMapper {

	private static final ObjectMapper MAPPER = new ObjectMapper();

	private CaseActivityPayloadMapper() {
	}

	public static Map<String, Object> parsePayload(String payloadJson) {
		if (payloadJson == null || payloadJson.isBlank()) {
			return Collections.emptyMap();
		}
		try {
			return MAPPER.readValue(payloadJson, new TypeReference<>() {
			});
		} catch (Exception ex) {
			return Collections.emptyMap();
		}
	}

	public static CaseActivityEventDetail detailFromPayload(Map<String, Object> payload) {
		if (payload == null || payload.isEmpty()) {
			return CaseActivityEventDetail.none();
		}

		CaseActivityDetailPattern pattern = parsePattern(payload);
		if (pattern == CaseActivityDetailPattern.SUBJECT) {
			return CaseActivityEventDetail.subject(parseSubjectType(payload), stringValue(payload, "subjectLabel"));
		}
		if (pattern == CaseActivityDetailPattern.TRANSFER || hasTransferFields(payload)) {
			String fromUnit = stringValue(payload, "fromUnitName");
			if (fromUnit == null) {
				fromUnit = stringValue(payload, "fromLabel");
			}
			String toUnit = firstNonBlank(
					stringValue(payload, "toUnitName"),
					stringValue(payload, "toLabel"),
					stringValue(payload, "unitName"));
			String targetOfficer = firstNonBlank(
					stringValue(payload, "targetOfficerUsername"),
					stringValue(payload, "officerUsername"));
			if (fromUnit != null || toUnit != null || targetOfficer != null) {
				return CaseActivityEventDetail.transfer(fromUnit, toUnit, targetOfficer);
			}
		}
		return CaseActivityEventDetail.none();
	}

	public static CaseActivityEventDetail detailFromJson(String payloadJson) {
		return detailFromPayload(parsePayload(payloadJson));
	}

	public static Map<String, Object> withTransferDetail(
			Map<String, Object> payload,
			String fromLabel,
			String toLabel,
			String targetOfficerUsername) {
		Map<String, Object> merged = new LinkedHashMap<>(payload);
		merged.put("pattern", CaseActivityDetailPattern.TRANSFER.name());
		putIfPresent(merged, "fromUnitName", fromLabel);
		putIfPresent(merged, "toUnitName", toLabel);
		putIfPresent(merged, "targetOfficerUsername", targetOfficerUsername);
		return merged;
	}

	public static Map<String, Object> withSubjectDetail(
			Map<String, Object> payload,
			CaseActivitySubjectType subjectType,
			String subjectLabel) {
		Map<String, Object> merged = new LinkedHashMap<>(payload);
		merged.put("pattern", CaseActivityDetailPattern.SUBJECT.name());
		merged.put("subjectType", subjectType.name());
		putIfPresent(merged, "subjectLabel", subjectLabel);
		return merged;
	}

	public static String toJson(Map<String, Object> payload) {
		if (payload == null || payload.isEmpty()) {
			return null;
		}
		try {
			return MAPPER.writeValueAsString(payload);
		} catch (Exception ex) {
			throw new IllegalStateException("Failed to serialize activity payload", ex);
		}
	}

	private static CaseActivityDetailPattern parsePattern(Map<String, Object> payload) {
		Object raw = payload.get("pattern");
		if (raw instanceof String name) {
			try {
				return CaseActivityDetailPattern.valueOf(name);
			} catch (IllegalArgumentException ignored) {
				return CaseActivityDetailPattern.NONE;
			}
		}
		if (payload.containsKey("subjectType")) {
			return CaseActivityDetailPattern.SUBJECT;
		}
		return CaseActivityDetailPattern.NONE;
	}

	private static CaseActivitySubjectType parseSubjectType(Map<String, Object> payload) {
		Object raw = payload.get("subjectType");
		if (raw instanceof String name) {
			try {
				return CaseActivitySubjectType.valueOf(name);
			} catch (IllegalArgumentException ignored) {
				return null;
			}
		}
		return null;
	}

	private static boolean hasTransferFields(Map<String, Object> payload) {
		return stringValue(payload, "fromUnitName") != null
				|| stringValue(payload, "toUnitName") != null
				|| stringValue(payload, "unitName") != null
				|| stringValue(payload, "targetOfficerUsername") != null
				|| stringValue(payload, "officerUsername") != null;
	}

	private static void putIfPresent(Map<String, Object> map, String key, String value) {
		if (value != null && !value.isBlank()) {
			map.put(key, value);
		}
	}

	private static String stringValue(Map<String, Object> payload, String key) {
		Object value = payload.get(key);
		return value instanceof String text && !text.isBlank() ? text : null;
	}

	private static String firstNonBlank(String... values) {
		for (String value : values) {
			if (value != null && !value.isBlank()) {
				return value;
			}
		}
		return null;
	}
}
