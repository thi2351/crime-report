package com.crime_report.modules.caselocking.config;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.core.StringRedisTemplate;

import com.crime_report.modules.caselocking.service.AssignIntentService;
import com.crime_report.modules.caselocking.service.CaseLockService;
import com.crime_report.modules.caselocking.service.InMemoryAssignIntentService;
import com.crime_report.modules.caselocking.service.InMemoryCaseLockService;
import com.crime_report.modules.caselocking.service.RedisAssignIntentService;
import com.crime_report.modules.caselocking.service.RedisCaseLockService;

// ObjectProvider, not @ConditionalOnBean(RedisConnectionFactory.class), which resolves too early to see it.
@Configuration
class CaseLockServiceConfig {

	@Bean
	CaseLockService caseLockService(
			ObjectProvider<StringRedisTemplate> redisTemplateProvider,
			@Value("${app.case-lock.ttl-ms:120000}") long ttlMs) {
		StringRedisTemplate redis = redisTemplateProvider.getIfAvailable();
		return redis != null
				? new RedisCaseLockService(redis, ttlMs)
				: new InMemoryCaseLockService(ttlMs);
	}

	@Bean
	AssignIntentService assignIntentService(
			ObjectProvider<StringRedisTemplate> redisTemplateProvider,
			@Value("${app.assign-intent.ttl-ms:10000}") long ttlMs) {
		StringRedisTemplate redis = redisTemplateProvider.getIfAvailable();
		return redis != null
				? new RedisAssignIntentService(redis, ttlMs)
				: new InMemoryAssignIntentService(ttlMs);
	}
}
