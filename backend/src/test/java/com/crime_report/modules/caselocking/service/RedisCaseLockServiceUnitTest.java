package com.crime_report.modules.caselocking.service;

import com.crime_report.modules.caselocking.business.command.AcquireCaseLockResult;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Mocked-Redis coverage for {@link RedisCaseLockService#tryAcquire}'s retry-on-race branches. */
class RedisCaseLockServiceUnitTest {

	private static final UUID CASE_ID = UUID.randomUUID();
	private static final UUID OFFICER_ID = UUID.randomUUID();

	@Test
	void retriesWhenHolderVanishesBetweenFailedAcquireAndFollowUpGet() {
		RedisAtomicLockOps ops = mock(RedisAtomicLockOps.class);
		when(ops.acquire(anyString(), anyString(), anyLong()))
				.thenReturn(false) // first attempt: key appears held
				.thenReturn(true); // retry: it's actually gone now, acquire succeeds
		when(ops.get(anyString())).thenReturn(null); // vanished by the time we check

		RedisCaseLockService service = new RedisCaseLockService(ops, 120_000L);
		AcquireCaseLockResult result = service.tryAcquire(CASE_ID, OFFICER_ID);

		assertThat(result.acquired()).isTrue();
		verify(ops, times(2)).acquire(anyString(), anyString(), anyLong());
	}

	@Test
	void doesNotRetryMoreThanOnceOnRepeatedVanishing() {
		RedisAtomicLockOps ops = mock(RedisAtomicLockOps.class);
		when(ops.acquire(anyString(), anyString(), anyLong())).thenReturn(false);
		when(ops.get(anyString())).thenReturn(null);

		RedisCaseLockService service = new RedisCaseLockService(ops, 120_000L);
		AcquireCaseLockResult result = service.tryAcquire(CASE_ID, OFFICER_ID);

		assertThat(result.acquired()).isFalse();
		verify(ops, times(2)).acquire(anyString(), anyString(), anyLong());
	}

	@Test
	void retriesWhenSameOfficersOwnTakeoverRacesASiblingRequest() {
		RedisAtomicLockOps ops = mock(RedisAtomicLockOps.class);
		// Matches RedisCaseLockService's private WirePayload format (can't reference it directly).
		String storedRaw = "{\"officerId\":\"" + OFFICER_ID + "\",\"lockToken\":\"stale-token\",\"lockedAtEpochMs\":"
				+ System.currentTimeMillis() + "}";
		when(ops.acquire(anyString(), anyString(), anyLong()))
				.thenReturn(false) // first attempt: same officer's own lock is still live
				.thenReturn(true); // retry after compareAndSet lost the race: now free, acquire succeeds
		when(ops.get(anyString())).thenReturn(storedRaw, (String) null);
		when(ops.compareAndSet(anyString(), anyString(), anyString(), anyLong())).thenReturn(false);

		RedisCaseLockService service = new RedisCaseLockService(ops, 120_000L);
		AcquireCaseLockResult result = service.tryAcquire(CASE_ID, OFFICER_ID);

		assertThat(result.acquired()).isTrue();
		verify(ops, times(2)).acquire(anyString(), anyString(), anyLong());
	}
}
