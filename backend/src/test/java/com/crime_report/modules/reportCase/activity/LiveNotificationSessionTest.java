package com.crime_report.modules.reportCase.activity;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import com.crime_report.modules.auth.domain.Jurisdiction;

import static org.assertj.core.api.Assertions.assertThat;

class LiveNotificationSessionTest {

	@Test
	void scopeAllMatchesAnyProvinceOrWard() {
		var session = sessionWith(true, List.of());

		assertThat(session.isInterestedIn("99", "0000")).isTrue();
	}

	@Test
	void provinceScopeMatchesSameProvinceRegardlessOfWard() {
		var session = sessionWith(false, List.of(
				new Jurisdiction("PROVINCE", "12", null, null, null)));

		assertThat(session.isInterestedIn("12", "7948")).isTrue();
		assertThat(session.isInterestedIn("12", "9999")).isTrue();
		assertThat(session.isInterestedIn("13", "7948")).isFalse();
	}

	@Test
	void wardScopeRequiresExactWardMatch() {
		var session = sessionWith(false, List.of(
				new Jurisdiction("WARD", "12", null, "7948", null)));

		assertThat(session.isInterestedIn("12", "7948")).isTrue();
		assertThat(session.isInterestedIn("12", "9999")).isFalse();
		assertThat(session.isInterestedIn("13", "7948")).isFalse();
	}

	@Test
	void anyMatchingJurisdictionInTheListIsSufficient() {
		var session = sessionWith(false, List.of(
				new Jurisdiction("WARD", "12", null, "7948", null),
				new Jurisdiction("WARD", "13", null, "2572", null)));

		assertThat(session.isInterestedIn("13", "2572")).isTrue();
		assertThat(session.isInterestedIn("14", "0001")).isFalse();
	}

	private static LiveNotificationSession sessionWith(boolean scopeAll, List<Jurisdiction> jurisdictions) {
		return new LiveNotificationSession("test-session", new SseEmitter(), scopeAll, jurisdictions);
	}
}
