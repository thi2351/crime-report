package com.crime_report.modules.caselocking.service;

import com.crime_report.modules.caselocking.business.command.AcquireCaseLockResult;
import com.crime_report.modules.caselocking.domain.CaseLockStatus;
import com.crime_report.modules.caselocking.domain.CaseLockValue;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Constructed by {@link CaseLockServiceConfig}; see its class comment for why. */
public class RedisCaseLockService implements CaseLockService {

	private static final String KEY_PREFIX = "case_lock:";
	private static final ObjectMapper MAPPER = new ObjectMapper();

	// Epoch millis, not Instant — no jackson-datatype-jsr310 on the classpath here.
	private record WirePayload(UUID officerId, String lockToken, long lockedAtEpochMs) {
	}

	// Acquires if absent or already ours (rotating the token either way); otherwise returns the
	// current holder's raw value untouched. One atomic script — no GET-then-decide race window.
	private static final RedisScript<String> ACQUIRE_SCRIPT = RedisScript.of("""
			local current = redis.call('GET', KEYS[1])
			if current == false or cjson.decode(current)['officerId'] == ARGV[1] then
			  redis.call('SET', KEYS[1], ARGV[2], 'PX', ARGV[3])
			  return nil
			end
			return current
			""", String.class);

	private final RedisAtomicLockOps ops;
	private final long ttlMs;

	public RedisCaseLockService(StringRedisTemplate redis, long ttlMs) {
		this(new RedisAtomicLockOps(redis), ttlMs);
	}

	/** Seam for unit tests to inject a mocked {@link RedisAtomicLockOps}. */
	RedisCaseLockService(RedisAtomicLockOps ops, long ttlMs) {
		this.ops = ops;
		this.ttlMs = ttlMs;
	}

	@Override
	public AcquireCaseLockResult tryAcquire(UUID caseId, UUID officerId) {
		String redisKey = key(caseId);
		String lockToken = UUID.randomUUID().toString();
		String payload = serialize(new CaseLockValue(officerId, lockToken, Instant.now()));

		String conflictRaw = ops.execute(
				ACQUIRE_SCRIPT, List.of(redisKey), officerId.toString(), payload, String.valueOf(ttlMs));
		if (conflictRaw == null) {
			return new AcquireCaseLockResult(true, lockToken, officerId);
		}

		CaseLockValue stored = deserialize(conflictRaw);
		Long pttl = ops.getExpireMs(redisKey);
		Instant expiresAt = pttl != null && pttl > 0 ? Instant.now().plusMillis(pttl) : null;
		return new AcquireCaseLockResult(false, null, stored.officerId(), expiresAt);
	}

	@Override
	public void heartbeat(UUID caseId, UUID officerId, String lockToken) {
		String redisKey = key(caseId);
		String raw = ops.get(redisKey);
		if (raw == null) {
			throw new CaseLockException(CaseLockException.Reason.NOT_FOUND);
		}
		CaseLockValue stored = deserialize(raw);
		if (!stored.officerId().equals(officerId)) {
			throw new CaseLockException(CaseLockException.Reason.NOT_OWNED);
		}
		if (!stored.lockToken().equals(lockToken)) {
			throw new CaseLockException(CaseLockException.Reason.INVALID_TOKEN);
		}
		if (!ops.compareAndExpire(redisKey, raw, ttlMs)) {
			throw new CaseLockException(CaseLockException.Reason.INVALID_TOKEN);
		}
	}

	@Override
	public void release(UUID caseId, UUID officerId, String lockToken) {
		String redisKey = key(caseId);
		String raw = ops.get(redisKey);
		if (raw == null) {
			throw new CaseLockException(CaseLockException.Reason.NOT_FOUND);
		}
		CaseLockValue stored = deserialize(raw);
		if (!stored.officerId().equals(officerId)) {
			throw new CaseLockException(CaseLockException.Reason.NOT_OWNED);
		}
		if (!stored.lockToken().equals(lockToken)) {
			throw new CaseLockException(CaseLockException.Reason.INVALID_TOKEN);
		}
		if (!ops.compareAndDelete(redisKey, raw)) {
			throw new CaseLockException(CaseLockException.Reason.INVALID_TOKEN);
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
			throw new CaseLockException(CaseLockException.Reason.NOT_OWNED);
		}
		if (lockToken != null && !lockToken.isBlank() && !stored.lockToken().equals(lockToken)) {
			throw new CaseLockException(CaseLockException.Reason.INVALID_TOKEN);
		}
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
