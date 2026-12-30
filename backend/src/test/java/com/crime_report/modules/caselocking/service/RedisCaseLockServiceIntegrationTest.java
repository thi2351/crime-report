package com.crime_report.modules.caselocking.service;

import com.crime_report.modules.caselocking.business.command.AcquireCaseLockResult;
import com.crime_report.modules.caselocking.service.CaseLockException;
import com.crime_report.modules.caselocking.service.CaseLockService;
import com.crime_report.testsupport.AbstractRedisIntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.util.UUID;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RedisCaseLockServiceIntegrationTest extends AbstractRedisIntegrationTest {

	private static final UUID OFFICER_A = UUID.fromString("b0000001-0000-4000-8000-000000000012");
	private static final UUID OFFICER_B = UUID.fromString("b0000001-0000-4000-8000-000000000013");

	@Autowired
	private CaseLockService lockService;

	@Autowired
	private StringRedisTemplate redis;

	@Test
	void acquireIsBackedByRedisNotTheInMemoryFallback() {
		// Checks Redis directly rather than through the interface, which wouldn't catch a silent fallback.
		UUID caseId = UUID.randomUUID();
		AcquireCaseLockResult acquired = lockService.tryAcquire(caseId, OFFICER_A);
		assertThat(acquired.acquired()).isTrue();

		String redisKey = "case_lock:" + caseId;
		assertThat(redis.opsForValue().get(redisKey)).isNotNull().contains(OFFICER_A.toString());

		lockService.release(caseId, OFFICER_A, acquired.lockToken());
		assertThat(redis.opsForValue().get(redisKey)).isNull();
	}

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
	void sameOfficerReacquiringStillLiveLockRotatesTokenInsteadOfConflicting() {
		UUID caseId = UUID.randomUUID();
		AcquireCaseLockResult first = lockService.tryAcquire(caseId, OFFICER_A);
		assertThat(first.acquired()).isTrue();

		AcquireCaseLockResult second = lockService.tryAcquire(caseId, OFFICER_A);
		assertThat(second.acquired()).isTrue();
		assertThat(second.lockedByOfficerId()).isEqualTo(OFFICER_A);
		assertThat(second.lockToken()).isNotEqualTo(first.lockToken());

		assertThatThrownBy(() -> lockService.heartbeat(caseId, OFFICER_A, first.lockToken()))
				.isInstanceOf(CaseLockException.class)
				.hasMessage("INVALID_TOKEN");
		lockService.heartbeat(caseId, OFFICER_A, second.lockToken());

		AcquireCaseLockResult otherOfficerConflict = lockService.tryAcquire(caseId, OFFICER_B);
		assertThat(otherOfficerConflict.acquired()).isFalse();
		assertThat(otherOfficerConflict.lockedByOfficerId()).isEqualTo(OFFICER_A);
	}

	@Test
	void wrongTokenHeartbeatDoesNotExtend() {
		UUID caseId = UUID.randomUUID();
		AcquireCaseLockResult acquired = lockService.tryAcquire(caseId, OFFICER_A);
		assertThat(acquired.acquired()).isTrue();

		assertThatThrownBy(() -> lockService.heartbeat(caseId, OFFICER_A, "wrong-token"))
				.isInstanceOf(CaseLockException.class)
				.hasMessage("INVALID_TOKEN");
	}

	@Test
	void validateOwnerLockRejectsBlankTokenWhenOfficerHoldsLock() {
		UUID caseId = UUID.randomUUID();
		AcquireCaseLockResult acquired = lockService.tryAcquire(caseId, OFFICER_A);
		assertThat(acquired.acquired()).isTrue();

		assertThatThrownBy(() -> lockService.validateOwnerLock(caseId, OFFICER_A, null))
				.isInstanceOf(CaseLockException.class)
				.hasMessage("INVALID_TOKEN");
		assertThatThrownBy(() -> lockService.validateOwnerLock(caseId, OFFICER_A, " "))
				.isInstanceOf(CaseLockException.class)
				.hasMessage("INVALID_TOKEN");
		lockService.validateOwnerLock(caseId, OFFICER_A, acquired.lockToken());
	}
}
