package com.crime_report.modules.reportCase.activity;

import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.crime_report.modules.auth.domain.AccountType;
import com.crime_report.modules.auth.domain.CurrentUser;
import com.crime_report.modules.auth.domain.Jurisdiction;
import com.crime_report.modules.auth.domain.RoleCode;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * {@code SseEmitter.complete()}/{@code onCompletion(...)} only actually fire once the emitter is
 * attached to a real async request (via Spring MVC's internal {@code initialize(Handler)}, which is
 * not reachable from a plain unit test) — so session-removal-on-disconnect is verified live against
 * the real docker-compose stack instead (see the story's Test plan), not here.
 */
class LiveNotificationRegistryTest {

	private static final long TIMEOUT_MILLIS = 60_000L;

	@Test
	void registerAddsAnOpenSession() {
		var registry = new LiveNotificationRegistry();

		registry.register(wardScopedUser("12", "7948"), TIMEOUT_MILLIS);

		assertThat(registry.openSessionCount()).isEqualTo(1);
	}

	private static CurrentUser wardScopedUser(String provinceCode, String wardCode) {
		return new CurrentUser(
				UUID.randomUUID(), "officer.demo", AccountType.INTERNAL, List.of(RoleCode.DUTY_OFFICER),
				List.of(new Jurisdiction("WARD", provinceCode, null, wardCode, null)));
	}
}
