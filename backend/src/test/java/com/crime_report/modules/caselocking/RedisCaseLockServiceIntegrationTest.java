package com.crime_report.modules.caselocking;

import com.crime_report.modules.caselocking.business.command.AcquireCaseLockResult;
import com.crime_report.modules.caselocking.service.CaseLockService;
import com.crime_report.testsupport.AbstractRedisIntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.UUID;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RedisCaseLockServiceIntegrationTest extends AbstractRedisIntegrationTest {

	private static final UUID OFFICER_A = UUID.fromString("b0000001-0000-4000-8000-000000000012");
	private static final UUID OFFICER_B = UUID.fromString("b0000001-0000-4000-8000-000000000013");

	@Autowired
	private CaseLockService lockService;

	@Test
	void heartbeatExtendsTtlBeforeExpiry() throws Exception {
		UUID caseId = UUID.randomUUID();
		AcquireCaseLockResult acquired = lockService.tryAcquire(caseId, OFFICER_A);
		assertThat(acquired.acquired()).isTrue();

		TimeUnit.MILLISECONDS.sleep(2500);

		lockService.heartbeat(caseId, OFFICER_A, acquired.lockToken());

		AcquireCaseLockResult conflict = lockService.tryAcquire(caseId, OFFICER_B);
		assertThat(conflict.acquired()).isFalse();
		assertThat(conflict.lockedByOfficerId()).isEqualTo(OFFICER_A);
	}

	@Test
	void lockExpiresWithoutHeartbeat() throws Exception {
		UUID caseId = UUID.randomUUID();
		AcquireCaseLockResult acquired = lockService.tryAcquire(caseId, OFFICER_A);
		assertThat(acquired.acquired()).isTrue();

		TimeUnit.MILLISECONDS.sleep(4500);

		AcquireCaseLockResult second = lockService.tryAcquire(caseId, OFFICER_B);
		assertThat(second.acquired()).isTrue();
		assertThat(second.lockedByOfficerId()).isEqualTo(OFFICER_B);
	}

	@Test
	void wrongTokenHeartbeatDoesNotExtend() {
		UUID caseId = UUID.randomUUID();
		AcquireCaseLockResult acquired = lockService.tryAcquire(caseId, OFFICER_A);
		assertThat(acquired.acquired()).isTrue();

		assertThatThrownBy(() -> lockService.heartbeat(caseId, OFFICER_A, "wrong-token"))
				.isInstanceOf(IllegalStateException.class)
				.hasMessage("INVALID_TOKEN");
	}
}
