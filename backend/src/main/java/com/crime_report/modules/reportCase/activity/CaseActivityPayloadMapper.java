package com.crime_report.modules.reportCase.activity;

import com.crime_report.modules.reportCase.activity.CaseActivitySubjectType;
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

	public static Map<String, Object> withTransferDetail(
			Map<String, Object> payload,
			String fromLabel,
			String toLabel,
			String targetOfficerUsername) {
		Map<String, Object> merged = new LinkedHashMap<>(payload);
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

	private static void putIfPresent(Map<String, Object> map, String key, String value) {
		if (value != null && !value.isBlank()) {
			map.put(key, value);
		}
	}
}
