package com.crime_report.modules.caselocking.service;

import com.crime_report.modules.caselocking.business.command.AcquireCaseLockResult;
import com.crime_report.modules.caselocking.domain.CaseLockStatus;
import com.crime_report.modules.caselocking.domain.CaseLockValue;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/** Constructed by {@link CaseLockServiceConfig}; see its class comment for why. */
class RedisCaseLockService implements CaseLockService {

	private static final String KEY_PREFIX = "case_lock:";
	private static final ObjectMapper MAPPER = new ObjectMapper();

	// Epoch millis, not Instant — no jackson-datatype-jsr310 on the classpath here.
	private record WirePayload(UUID officerId, String lockToken, long lockedAtEpochMs) {
	}

	private final RedisAtomicLockOps ops;
	private final long ttlMs;

	RedisCaseLockService(StringRedisTemplate redis, long ttlMs) {
		this(new RedisAtomicLockOps(redis), ttlMs);
	}

	/** Seam for unit tests to inject a mocked {@link RedisAtomicLockOps}. */
	RedisCaseLockService(RedisAtomicLockOps ops, long ttlMs) {
		this.ops = ops;
		this.ttlMs = ttlMs;
	}

	@Override
	public AcquireCaseLockResult tryAcquire(UUID caseId, UUID officerId) {
		return tryAcquire(caseId, officerId, true);
	}

	private AcquireCaseLockResult tryAcquire(UUID caseId, UUID officerId, boolean allowRetryOnRace) {
		String redisKey = key(caseId);
		String lockToken = UUID.randomUUID().toString();
		String payload = serialize(new CaseLockValue(officerId, lockToken, Instant.now()));

		if (ops.acquire(redisKey, payload, ttlMs)) {
			return new AcquireCaseLockResult(true, lockToken, officerId);
		}

		// Same officer's still-live lock (duplicate tab, reconnect) — rotate the token instead of a false conflict.
		String raw = ops.get(redisKey);
		if (raw == null) {
			// Holder released/expired between acquire and this GET — retry once.
			return allowRetryOnRace ? tryAcquire(caseId, officerId, false) : conflictResult(caseId);
		}

		CaseLockValue stored = deserialize(raw);
		if (stored.officerId().equals(officerId)) {
			if (ops.compareAndSet(redisKey, raw, payload, ttlMs)) {
				return new AcquireCaseLockResult(true, lockToken, officerId);
			}
			// Same race, one step later — retry once instead of a false self-conflict.
			if (allowRetryOnRace) {
				return tryAcquire(caseId, officerId, false);
			}
		}

		return conflictResult(caseId);
	}

	@Override
	public void heartbeat(UUID caseId, UUID officerId, String lockToken) {
		String redisKey = key(caseId);
		String raw = ops.get(redisKey);
		if (raw == null) {
			throw new IllegalStateException("NOT_FOUND");
		}
		CaseLockValue stored = deserialize(raw);
		if (!stored.officerId().equals(officerId)) {
			throw new IllegalStateException("NOT_OWNED");
		}
		if (!stored.lockToken().equals(lockToken)) {
			throw new IllegalStateException("INVALID_TOKEN");
		}
		if (!ops.compareAndExpire(redisKey, raw, ttlMs)) {
			throw new IllegalStateException("INVALID_TOKEN");
		}
	}

	@Override
	public void release(UUID caseId, UUID officerId, String lockToken) {
		String redisKey = key(caseId);
		String raw = ops.get(redisKey);
		if (raw == null) {
			throw new IllegalStateException("NOT_FOUND");
		}
		CaseLockValue stored = deserialize(raw);
		if (!stored.officerId().equals(officerId)) {
			throw new IllegalStateException("NOT_OWNED");
		}
		if (!stored.lockToken().equals(lockToken)) {
			throw new IllegalStateException("INVALID_TOKEN");
		}
		if (!ops.compareAndDelete(redisKey, raw)) {
			throw new IllegalStateException("INVALID_TOKEN");
		}
	}

	@Override
	public Optional<CaseLockStatus> getStatus(UUID caseId) {
		String redisKey = key(caseId);
		String raw = ops.get(redisKey);
		if (raw == null) {
			return Optional.empty();
		}
		CaseLockValue value = deserialize(raw);
		Long pttl = ops.getExpireMs(redisKey);
		Instant expiresAt = pttl != null && pttl > 0
				? Instant.now().plusMillis(pttl)
				: null;
		return Optional.of(new CaseLockStatus(value.officerId(), value.lockedAt(), expiresAt));
	}

	@Override
	public void validateOwnerLock(UUID caseId, UUID officerId, String lockToken) {
		String redisKey = key(caseId);
		String raw = ops.get(redisKey);
		if (raw == null) {
			return;
		}
		CaseLockValue stored = deserialize(raw);
		if (!stored.officerId().equals(officerId)) {
			throw new IllegalStateException("NOT_OWNED");
		}
		if (lockToken != null && !lockToken.isBlank() && !stored.lockToken().equals(lockToken)) {
			throw new IllegalStateException("INVALID_TOKEN");
		}
	}

	private AcquireCaseLockResult conflictResult(UUID caseId) {
		return getStatus(caseId)
				.map(status -> new AcquireCaseLockResult(
						false,
						null,
						status.lockedByOfficerId(),
						status.expiresAt()))
				.orElseGet(() -> new AcquireCaseLockResult(false, null, null, null));
	}

	private String key(UUID caseId) {
		return KEY_PREFIX + caseId;
	}

	private static String serialize(CaseLockValue value) {
		try {
			return MAPPER.writeValueAsString(new WirePayload(
					value.officerId(), value.lockToken(), value.lockedAt().toEpochMilli()));
		} catch (JsonProcessingException ex) {
			throw new IllegalStateException("Failed to serialize case lock value", ex);
		}
	}

	private static CaseLockValue deserialize(String raw) {
		try {
			WirePayload wire = MAPPER.readValue(raw, WirePayload.class);
			return new CaseLockValue(wire.officerId(), wire.lockToken(), Instant.ofEpochMilli(wire.lockedAtEpochMs()));
		} catch (JsonProcessingException ex) {
			throw new IllegalStateException("Failed to deserialize case lock value", ex);
		}
	}
}
