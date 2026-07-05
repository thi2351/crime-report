package com.crime_report.modules.caselocking.service;

import com.crime_report.modules.caselocking.business.command.AcquireCaseLockResult;
import com.crime_report.modules.caselocking.domain.CaseLockStatus;
import com.crime_report.modules.caselocking.domain.CaseLockValue;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
@ConditionalOnBean(RedisConnectionFactory.class)
class RedisCaseLockService implements CaseLockService {

	private static final String KEY_PREFIX = "case_lock:";
	private static final ObjectMapper MAPPER = new ObjectMapper().findAndRegisterModules();

	private static final RedisScript<Long> HEARTBEAT_SCRIPT = RedisScript.of("""
			if redis.call('GET', KEYS[1]) == ARGV[1] then
			  return redis.call('PEXPIRE', KEYS[1], ARGV[2])
			else
			  return 0
			end
			""", Long.class);

	private static final RedisScript<Long> RELEASE_SCRIPT = RedisScript.of("""
			if redis.call('GET', KEYS[1]) == ARGV[1] then
			  return redis.call('DEL', KEYS[1])
			else
			  return 0
			end
			""", Long.class);

	private final StringRedisTemplate redis;
	private final long ttlMs;

	RedisCaseLockService(
			StringRedisTemplate redis,
			@Value("${app.case-lock.ttl-ms:120000}") long ttlMs) {
		this.redis = redis;
		this.ttlMs = ttlMs;
	}

	@Override
	public AcquireCaseLockResult tryAcquire(UUID caseId, UUID officerId) {
		String lockToken = UUID.randomUUID().toString();
		CaseLockValue value = new CaseLockValue(officerId, lockToken, Instant.now());
		String payload = serialize(value);
		Boolean acquired = redis.opsForValue().setIfAbsent(key(caseId), payload, java.time.Duration.ofMillis(ttlMs));
		if (Boolean.TRUE.equals(acquired)) {
			return new AcquireCaseLockResult(true, lockToken, officerId);
		}
		return conflictResult(caseId);
	}

	@Override
	public void heartbeat(UUID caseId, UUID officerId, String lockToken) {
		String redisKey = key(caseId);
		String raw = redis.opsForValue().get(redisKey);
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
		Long updated = redis.execute(HEARTBEAT_SCRIPT, List.of(redisKey), raw, String.valueOf(ttlMs));
		if (updated == null || updated == 0L) {
			throw new IllegalStateException("INVALID_TOKEN");
		}
	}

	@Override
	public void release(UUID caseId, UUID officerId, String lockToken) {
		String redisKey = key(caseId);
		String raw = redis.opsForValue().get(redisKey);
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
		Long deleted = redis.execute(RELEASE_SCRIPT, List.of(redisKey), raw);
		if (deleted == null || deleted == 0L) {
			throw new IllegalStateException("INVALID_TOKEN");
		}
	}

	@Override
	public Optional<CaseLockStatus> getStatus(UUID caseId) {
		String redisKey = key(caseId);
		String raw = redis.opsForValue().get(redisKey);
		if (raw == null) {
			return Optional.empty();
		}
		CaseLockValue value = deserialize(raw);
		Long pttl = redis.getExpire(redisKey, java.util.concurrent.TimeUnit.MILLISECONDS);
		Instant expiresAt = pttl != null && pttl > 0
				? Instant.now().plusMillis(pttl)
				: null;
		return Optional.of(new CaseLockStatus(value.officerId(), value.lockedAt(), expiresAt));
	}

	@Override
	public void validateOwnerLock(UUID caseId, UUID officerId, String lockToken) {
		String redisKey = key(caseId);
		String raw = redis.opsForValue().get(redisKey);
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
			return MAPPER.writeValueAsString(value);
		} catch (JsonProcessingException ex) {
			throw new IllegalStateException("Failed to serialize case lock value", ex);
		}
	}

	private static CaseLockValue deserialize(String raw) {
		try {
			return MAPPER.readValue(raw, CaseLockValue.class);
		} catch (JsonProcessingException ex) {
			throw new IllegalStateException("Failed to deserialize case lock value", ex);
		}
	}
}
