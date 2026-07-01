package com.crime_report.modules.urgencyscoring.domain;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.util.List;
import java.util.Map;

public final class UrgencyAnswerMaps {

	public static final String CODE_HAS_WEAPON = "HAS_WEAPON";
	public static final String CODE_IS_HAPPENING_NOW = "IS_HAPPENING_NOW";
	public static final String CODE_HAS_INJURED_PEOPLE = "HAS_INJURED_PEOPLE";

	private static final ObjectMapper MAPPER = new ObjectMapper();

	private UrgencyAnswerMaps() {
	}

	public static boolean isTrue(Map<String, Boolean> answers, String criterionCode) {
		return Boolean.TRUE.equals(answers.get(criterionCode));
	}

	public static boolean hasWeapon(Map<String, Boolean> answers) {
		return isTrue(answers, CODE_HAS_WEAPON);
	}

	public static boolean isHappeningNow(Map<String, Boolean> answers) {
		return isTrue(answers, CODE_IS_HAPPENING_NOW);
	}

	public static boolean hasInjuredPeople(Map<String, Boolean> answers) {
		return isTrue(answers, CODE_HAS_INJURED_PEOPLE);
	}

	public static boolean isHappeningNow(String urgencyAnswersJson, boolean legacyColumnValue) {
		if (urgencyAnswersJson != null && !urgencyAnswersJson.isBlank()) {
			return isHappeningNow(fromJson(urgencyAnswersJson));
		}
		return legacyColumnValue;
	}

	public record LegacyMirrorBooleans(boolean hasWeapon, boolean isHappeningNow, boolean hasInjuredPeople) {
	}

	public static LegacyMirrorBooleans legacyMirrorBooleans(Map<String, Boolean> answers) {
		return new LegacyMirrorBooleans(
				hasWeapon(answers),
				isHappeningNow(answers),
				hasInjuredPeople(answers));
	}

	public static LegacyMirrorBooleans legacyMirrorBooleansFromJson(String urgencyAnswersJson) {
		return legacyMirrorBooleans(fromJson(urgencyAnswersJson));
	}

	public static String toJson(Map<String, Boolean> answers) {
		try {
			return MAPPER.writeValueAsString(answers);
		} catch (JsonProcessingException e) {
			throw new IllegalStateException("Failed to serialize urgency answers", e);
		}
	}

	public static Map<String, Boolean> fromJson(String json) {
		if (json == null || json.isBlank()) {
			return Map.of();
		}
		try {
			return MAPPER.readValue(json, new TypeReference<>() {
			});
		} catch (JsonProcessingException e) {
			throw new IllegalStateException("Failed to deserialize urgency answers", e);
		}
	}

	public static void validateAgainstEnabled(Map<String, Boolean> answers, List<UrgencyCriterion> enabled) {
		var enabledCodes = enabled.stream().map(UrgencyCriterion::code).collect(java.util.stream.Collectors.toSet());
		for (var entry : answers.entrySet()) {
			if (Boolean.TRUE.equals(entry.getValue()) && !enabledCodes.contains(entry.getKey())) {
				throw new IllegalArgumentException("Answer not enabled: " + entry.getKey());
			}
		}
	}
}
