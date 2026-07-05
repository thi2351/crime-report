package com.crime_report.modules.caselocking.service;

import com.crime_report.modules.caselocking.business.command.AcquireCaseLockResult;
import com.crime_report.modules.caselocking.domain.CaseLockStatus;
import com.crime_report.modules.caselocking.domain.CaseLockValue;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Service
@ConditionalOnMissingBean(RedisConnectionFactory.class)
class InMemoryCaseLockService implements CaseLockService {

	private final Map<UUID, CaseLockValue> locks = new ConcurrentHashMap<>();
	private final long ttlMs;

	InMemoryCaseLockService(@Value("${app.case-lock.ttl-ms:120000}") long ttlMs) {
		this.ttlMs = ttlMs;
	}

	@Override
	public AcquireCaseLockResult tryAcquire(UUID caseId, UUID officerId) {
		String lockToken = UUID.randomUUID().toString();
		CaseLockValue candidate = new CaseLockValue(officerId, lockToken, Instant.now());
		CaseLockValue existing = locks.putIfAbsent(caseId, candidate);
		if (existing == null) {
			return new AcquireCaseLockResult(true, lockToken, officerId);
		}
		if (isExpired(existing)) {
			if (locks.remove(caseId, existing)) {
				CaseLockValue raced = locks.putIfAbsent(caseId, candidate);
				if (raced == null) {
					return new AcquireCaseLockResult(true, lockToken, officerId);
				}
				existing = raced;
			} else {
				return tryAcquire(caseId, officerId);
			}
		}
		return new AcquireCaseLockResult(
				false,
				null,
				existing.officerId(),
				expiresAt(existing));
	}

	@Override
	public void heartbeat(UUID caseId, UUID officerId, String lockToken) {
		CaseLockValue existing = requireActive(caseId);
		assertOwner(existing, officerId, lockToken);
		locks.put(caseId, new CaseLockValue(officerId, lockToken, Instant.now()));
	}

	@Override
	public void release(UUID caseId, UUID officerId, String lockToken) {
		CaseLockValue existing = requireActive(caseId);
		assertOwner(existing, officerId, lockToken);
		locks.remove(caseId, existing);
	}

	@Override
	public Optional<CaseLockStatus> getStatus(UUID caseId) {
		CaseLockValue existing = locks.get(caseId);
		if (existing == null || isExpired(existing)) {
			if (existing != null) {
				locks.remove(caseId, existing);
			}
			return Optional.empty();
		}
		return Optional.of(new CaseLockStatus(existing.officerId(), existing.lockedAt(), expiresAt(existing)));
	}

	@Override
	public void validateOwnerLock(UUID caseId, UUID officerId, String lockToken) {
		CaseLockValue existing = locks.get(caseId);
		if (existing == null || isExpired(existing)) {
			if (existing != null) {
				locks.remove(caseId, existing);
			}
			return;
		}
		if (!existing.officerId().equals(officerId)) {
			throw new IllegalStateException("NOT_OWNED");
		}
		if (lockToken != null && !lockToken.isBlank() && !existing.lockToken().equals(lockToken)) {
			throw new IllegalStateException("INVALID_TOKEN");
		}
	}

	private CaseLockValue requireActive(UUID caseId) {
		CaseLockValue existing = locks.get(caseId);
		if (existing == null || isExpired(existing)) {
			if (existing != null) {
				locks.remove(caseId, existing);
			}
			throw new IllegalStateException("NOT_FOUND");
		}
		return existing;
	}

	private void assertOwner(CaseLockValue existing, UUID officerId, String lockToken) {
		if (!existing.officerId().equals(officerId)) {
			throw new IllegalStateException("NOT_OWNED");
		}
		if (!existing.lockToken().equals(lockToken)) {
			throw new IllegalStateException("INVALID_TOKEN");
		}
	}

	private boolean isExpired(CaseLockValue value) {
		return Instant.now().isAfter(expiresAt(value));
	}

	private Instant expiresAt(CaseLockValue value) {
		return value.lockedAt().plusMillis(ttlMs);
	}
}
