package com.crime_report.modules.caselocking.service;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Fallback used by {@link CaseLockServiceConfig} when no RedisConnectionFactory bean exists. */
public class InMemoryAssignIntentService implements AssignIntentService {

	private record IntentValue(UUID commanderId, Instant acquiredAt) {
	}

	private final Map<UUID, IntentValue> intents = new ConcurrentHashMap<>();
	private final long ttlMs;

	public InMemoryAssignIntentService(long ttlMs) {
		this.ttlMs = ttlMs;
	}

	@Override
	public boolean tryAcquire(UUID caseId, UUID commanderId) {
		// Strictly exclusive, even for the same commander — see RedisAssignIntentService.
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
		return false;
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
