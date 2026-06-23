package com.crime_report.shared.job;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
@Profile("!test")
public class RedisJobQueue implements JobQueue {

	private static final Logger log = LoggerFactory.getLogger(RedisJobQueue.class);

	private static final String QUEUE_KEY = "jobs:queue";

	private final StringRedisTemplate redis;

	public RedisJobQueue(StringRedisTemplate redis) {
		this.redis = redis;
	}

	@Override
	public void enqueue(JobPayload job) {
		redis.opsForList().leftPush(QUEUE_KEY, encode(job));
	}

	@Override
	public Optional<JobPayload> poll() {
		String raw = redis.opsForList().rightPop(QUEUE_KEY);
		if (raw == null || raw.isBlank()) {
			return Optional.empty();
		}
		try {
			return Optional.of(decode(raw));
		}
		catch (IllegalArgumentException ex) {
			log.warn("Dropping corrupt job queue payload: {}", raw, ex);
			return Optional.empty();
		}
	}

	static String encode(JobPayload job) {
		return job.type().name() + ":" + job.referenceId();
	}

	static JobPayload decode(String raw) {
		int separator = raw.indexOf(':');
		if (separator <= 0 || separator == raw.length() - 1) {
			throw new IllegalArgumentException("Invalid job queue payload: " + raw);
		}
		JobType type = JobType.valueOf(raw.substring(0, separator));
		String referenceId = raw.substring(separator + 1);
		return new JobPayload(type, referenceId, null);
	}
}
