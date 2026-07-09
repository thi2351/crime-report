package com.crime_report.modules.caselocking.service;

import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.TimeUnit;

/** Shared Redis compare-and-swap primitives for {@link RedisCaseLockService} and {@link RedisAssignIntentService}. */
final class RedisAtomicLockOps {

	private static final RedisScript<Long> COMPARE_AND_EXPIRE = RedisScript.of("""
			if redis.call('GET', KEYS[1]) == ARGV[1] then
			  return redis.call('PEXPIRE', KEYS[1], ARGV[2])
			else
			  return 0
			end
			""", Long.class);

	private static final RedisScript<Long> COMPARE_AND_DELETE = RedisScript.of("""
			if redis.call('GET', KEYS[1]) == ARGV[1] then
			  return redis.call('DEL', KEYS[1])
			else
			  return 0
			end
			""", Long.class);

	private static final RedisScript<Long> COMPARE_AND_SET = RedisScript.of("""
			if redis.call('GET', KEYS[1]) == ARGV[1] then
			  redis.call('SET', KEYS[1], ARGV[2], 'PX', ARGV[3])
			  return 1
			else
			  return 0
			end
			""", Long.class);

	private final StringRedisTemplate redis;

	RedisAtomicLockOps(StringRedisTemplate redis) {
		this.redis = redis;
	}

	/** Sets {@code key} to {@code value} with the given TTL, only if it doesn't already exist. */
	boolean acquire(String key, String value, long ttlMs) {
		Boolean acquired = redis.opsForValue().setIfAbsent(key, value, Duration.ofMillis(ttlMs));
		return Boolean.TRUE.equals(acquired);
	}

	String get(String key) {
		return redis.opsForValue().get(key);
	}

	Long getExpireMs(String key) {
		return redis.getExpire(key, TimeUnit.MILLISECONDS);
	}

	/** Renews the TTL only if the stored value still equals {@code expectedValue}. */
	boolean compareAndExpire(String key, String expectedValue, long ttlMs) {
		Long updated = redis.execute(COMPARE_AND_EXPIRE, List.of(key), expectedValue, String.valueOf(ttlMs));
		return updated != null && updated == 1L;
	}

	/** Deletes the key only if the stored value still equals {@code expectedValue}. */
	boolean compareAndDelete(String key, String expectedValue) {
		Long deleted = redis.execute(COMPARE_AND_DELETE, List.of(key), expectedValue);
		return deleted != null && deleted == 1L;
	}

	/** Replaces the stored value and TTL only if the current value still equals {@code expectedValue}. */
	boolean compareAndSet(String key, String expectedValue, String newValue, long ttlMs) {
		Long swapped = redis.execute(COMPARE_AND_SET, List.of(key), expectedValue, newValue, String.valueOf(ttlMs));
		return swapped != null && swapped == 1L;
	}
}
