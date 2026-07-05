package com.crime_report.modules.caselocking.service;

import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.UUID;

@Service
@ConditionalOnBean(RedisConnectionFactory.class)
class RedisAssignIntentService implements AssignIntentService {

	private static final String KEY_PREFIX = "assign_intent:";
	private static final long TTL_MS = 30_000L;

	private final StringRedisTemplate redis;

	RedisAssignIntentService(StringRedisTemplate redis) {
		this.redis = redis;
	}

	@Override
	public boolean tryAcquire(UUID caseId, UUID commanderId) {
		String key = key(caseId);
		String existing = redis.opsForValue().get(key);
		if (existing != null) {
			return existing.equals(commanderId.toString());
		}
		Boolean acquired = redis.opsForValue().setIfAbsent(
				key, commanderId.toString(), Duration.ofMillis(TTL_MS));
		return Boolean.TRUE.equals(acquired);
	}

	@Override
	public void release(UUID caseId, UUID commanderId) {
		String key = key(caseId);
		String existing = redis.opsForValue().get(key);
		if (commanderId.toString().equals(existing)) {
			redis.delete(key);
		}
	}

	private static String key(UUID caseId) {
		return KEY_PREFIX + caseId;
	}
}
