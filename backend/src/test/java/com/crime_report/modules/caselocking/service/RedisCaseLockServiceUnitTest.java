package com.crime_report.modules.caselocking.service;

import com.crime_report.modules.caselocking.business.command.AcquireCaseLockResult;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.script.RedisScript;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Mocked-Redis coverage for {@link RedisCaseLockService#tryAcquire}'s script-result mapping. */
class RedisCaseLockServiceUnitTest {

	private static final UUID CASE_ID = UUID.randomUUID();
	private static final UUID OFFICER_ID = UUID.randomUUID();
	private static final UUID OTHER_OFFICER_ID = UUID.randomUUID();

	@Test
	void acquiredWhenScriptReturnsNil() {
		RedisAtomicLockOps ops = mock(RedisAtomicLockOps.class);
		when(ops.execute(any(RedisScript.class), any(List.class), any(), any(), any())).thenReturn(null);

		AcquireCaseLockResult result = new RedisCaseLockService(ops, 120_000L).tryAcquire(CASE_ID, OFFICER_ID);

		assertThat(result.acquired()).isTrue();
		assertThat(result.lockedByOfficerId()).isEqualTo(OFFICER_ID);
	}

	@Test
	void conflictDecodesCurrentHolderAndExpiryWhenScriptReturnsExistingValue() {
		RedisAtomicLockOps ops = mock(RedisAtomicLockOps.class);
		String storedRaw = "{\"officerId\":\"" + OTHER_OFFICER_ID + "\",\"lockToken\":\"t\",\"lockedAtEpochMs\":"
				+ System.currentTimeMillis() + "}";
		when(ops.execute(any(RedisScript.class), any(List.class), any(), any(), any())).thenReturn(storedRaw);
		when(ops.getExpireMs(anyString())).thenReturn(60_000L);

		AcquireCaseLockResult result = new RedisCaseLockService(ops, 120_000L).tryAcquire(CASE_ID, OFFICER_ID);

		assertThat(result.acquired()).isFalse();
		assertThat(result.lockedByOfficerId()).isEqualTo(OTHER_OFFICER_ID);
	}
}
