package com.crime_report.shared.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.scheduling.annotation.EnableScheduling;

/** Runs the case-event outbox relay and the SSE heartbeat. Off in tests so background jobs can't interfere. */
@Configuration
@Profile("!test")
@EnableScheduling
public class SchedulingConfig {
}
