package com.crime_report.modules.reportCase.controller;

import java.time.Duration;

import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import com.crime_report.modules.auth.domain.CurrentUser;
import com.crime_report.modules.auth.service.CurrentUserService;
import com.crime_report.modules.reportCase.service.LiveNotificationRegistry;

@RestController
@RequestMapping("/api/internal/live-notifications")
public class LiveNotificationController {

	private static final long EMITTER_TIMEOUT_MILLIS = Duration.ofMinutes(30).toMillis();

	private final CurrentUserService currentUserService;
	private final LiveNotificationRegistry registry;

	public LiveNotificationController(CurrentUserService currentUserService, LiveNotificationRegistry registry) {
		this.currentUserService = currentUserService;
		this.registry = registry;
	}

	@GetMapping(produces = MediaType.TEXT_EVENT_STREAM_VALUE)
	public SseEmitter subscribe() {
		CurrentUser user = currentUserService.requireCurrentUser();
		return registry.register(user, EMITTER_TIMEOUT_MILLIS);
	}
}
