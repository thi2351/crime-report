package com.crime_report.shared.job;

import org.springframework.context.annotation.Profile;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

@Component
@Profile("!test")
public class RedisJobQueue implements JobQueue {

	private static final String QUEUE_KEY = "jobs:queue";

	private final StringRedisTemplate redis;

	public RedisJobQueue(StringRedisTemplate redis) {
		this.redis = redis;
	}

	@Override
	public void enqueue(JobPayload job) {
		// TODO: serialize payload and LPUSH to Redis
		redis.opsForList().leftPush(QUEUE_KEY, job.type().name() + ":" + job.referenceId());
	}
}
