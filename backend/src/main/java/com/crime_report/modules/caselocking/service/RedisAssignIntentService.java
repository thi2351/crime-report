package com.crime_report.modules.caselocking.service;

import org.springframework.data.redis.core.StringRedisTemplate;

import java.util.UUID;

/** Constructed conditionally by {@link CaseLockServiceConfig}; see its class comment. */
public class RedisAssignIntentService implements AssignIntentService {

	private static final String KEY_PREFIX = "assign_intent:";

	private final RedisAtomicLockOps ops;
	private final long ttlMs;

	public RedisAssignIntentService(StringRedisTemplate redis, long ttlMs) {
		this.ops = new RedisAtomicLockOps(redis);
		this.ttlMs = ttlMs;
	}

	@Override
	public boolean tryAcquire(UUID caseId, UUID commanderId) {
		// Strictly exclusive, even for the same commander — unlike the Edit Lock, no reconnect case to allow.
		return ops.acquire(key(caseId), commanderId.toString(), ttlMs);
	}

	@Override
	public void release(UUID caseId, UUID commanderId) {
		ops.compareAndDelete(key(caseId), commanderId.toString());
	}

	private static String key(UUID caseId) {
		return KEY_PREFIX + caseId;
	}
}
