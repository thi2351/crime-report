package com.crime_report.modules.caselocking.service;

import com.crime_report.modules.caselocking.business.command.AcquireCaseLockResult;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.UUID;

@Service
@Profile("!test")
class RedisCaseLockService implements CaseLockService {

	private static final String KEY_PREFIX = "case_lock:";

	private final StringRedisTemplate redis;
	private final Duration lockTtl;

	RedisCaseLockService(
			StringRedisTemplate redis,
			@Value("${app.case-lock.ttl-ms:120000}") long ttlMs) {
		this.redis = redis;
		this.lockTtl = Duration.ofMillis(ttlMs);
	}

	@Override
	public AcquireCaseLockResult tryAcquire(UUID caseId, UUID officerId) {
		// TODO: SET NX PX, serialize CaseLockValue JSON
		return new AcquireCaseLockResult(true, UUID.randomUUID().toString(), officerId);
	}

	@Override
	public void heartbeat(UUID caseId, UUID officerId, String lockToken) {
		// TODO: extend TTL if token + officer match
	}

	@Override
	public void release(UUID caseId, UUID officerId, String lockToken) {
		// TODO: delete key only when owner matches
	}

	private String key(UUID caseId) {
		return KEY_PREFIX + caseId;
	}
}
