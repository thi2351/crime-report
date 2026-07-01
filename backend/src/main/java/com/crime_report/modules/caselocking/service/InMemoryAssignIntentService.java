package com.crime_report.modules.caselocking.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Service
@ConditionalOnMissingBean(RedisConnectionFactory.class)
class InMemoryAssignIntentService implements AssignIntentService {

	private record IntentValue(UUID commanderId, Instant acquiredAt) {
	}

	private final Map<UUID, IntentValue> intents = new ConcurrentHashMap<>();
	private final long ttlMs;

	InMemoryAssignIntentService(@Value("${app.assign-intent.ttl-ms:30000}") long ttlMs) {
		this.ttlMs = ttlMs;
	}

	@Override
	public boolean tryAcquire(UUID caseId, UUID commanderId) {
		IntentValue candidate = new IntentValue(commanderId, Instant.now());
		IntentValue existing = intents.putIfAbsent(caseId, candidate);
		if (existing == null) {
			return true;
		}
		if (isExpired(existing)) {
			if (intents.remove(caseId, existing)) {
				return intents.putIfAbsent(caseId, candidate) == null;
			}
			return tryAcquire(caseId, commanderId);
		}
		return existing.commanderId().equals(commanderId);
	}

	@Override
	public void release(UUID caseId, UUID commanderId) {
		IntentValue existing = intents.get(caseId);
		if (existing != null && existing.commanderId().equals(commanderId)) {
			intents.remove(caseId, existing);
		}
	}

	private boolean isExpired(IntentValue value) {
		return Instant.now().isAfter(value.acquiredAt().plusMillis(ttlMs));
	}
}
