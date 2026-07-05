package com.crime_report.testsupport;

import java.util.LinkedHashMap;
import java.util.Map;

public final class UrgencyTestFixtures {

	private UrgencyTestFixtures() {
	}

	public static Map<String, Boolean> noAnswers() {
		return Map.of();
	}

	public static Map<String, Boolean> answers(
			boolean hasWeapon, boolean isHappeningNow, boolean hasInjuredPeople) {
		Map<String, Boolean> map = new LinkedHashMap<>();
		map.put("HAS_WEAPON", hasWeapon);
		map.put("IS_HAPPENING_NOW", isHappeningNow);
		map.put("HAS_INJURED_PEOPLE", hasInjuredPeople);
		return map;
	}
}
