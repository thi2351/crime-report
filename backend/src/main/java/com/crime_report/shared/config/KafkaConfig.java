package com.crime_report.shared.config;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.kafka.support.ExponentialBackOffWithMaxRetries;
import org.springframework.scheduling.annotation.EnableScheduling;

@Configuration
@Profile("!test")
@EnableScheduling
public class KafkaConfig {

	public static final String CASE_LIFECYCLE_EVENTS_TOPIC = "case-lifecycle-events";
	// DeadLetterPublishingRecoverer's actual default destination in this Spring Kafka version is
	// "{topic}-dlt" (verified empirically against a live broker — this project's default resolver
	// does NOT use the classic "{topic}.DLT" convention). Must exist explicitly since
	// KAFKA_AUTO_CREATE_TOPICS_ENABLE is false — otherwise the recoverer itself fails
	// once retries are exhausted, which can stop the listener container.
	private static final String CASE_LIFECYCLE_EVENTS_DLT = CASE_LIFECYCLE_EVENTS_TOPIC + "-dlt";
	private static final int MAX_CONSUMER_RETRIES = 3;

	@Bean
	NewTopic caseLifecycleEventsTopic() {
		return TopicBuilder.name(CASE_LIFECYCLE_EVENTS_TOPIC)
				.partitions(3)
				.replicas(1)
				.build();
	}

	@Bean
	NewTopic caseLifecycleEventsDeadLetterTopic() {
		// Same partition count as the source topic: DeadLetterPublishingRecoverer publishes
		// to the same partition number as the original record by default.
		return TopicBuilder.name(CASE_LIFECYCLE_EVENTS_DLT)
				.partitions(3)
				.replicas(1)
				.build();
	}

	// Applied to the default @KafkaListener container factory via Spring Boot's
	// single-CommonErrorHandler-bean autoconfiguration (ConcurrentKafkaListenerContainerFactoryConfigurer
	// picks up any lone CommonErrorHandler bean automatically) — no explicit factory wiring needed
	// as long as only one such bean exists in the context.
	@Bean
	DefaultErrorHandler kafkaListenerErrorHandler(KafkaTemplate<Object, Object> kafkaTemplate) {
		var recoverer = new DeadLetterPublishingRecoverer(kafkaTemplate);
		var backOff = new ExponentialBackOffWithMaxRetries(MAX_CONSUMER_RETRIES);
		backOff.setInitialInterval(1000L);
		backOff.setMultiplier(2.0);
		return new DefaultErrorHandler(recoverer, backOff);
	}
}
