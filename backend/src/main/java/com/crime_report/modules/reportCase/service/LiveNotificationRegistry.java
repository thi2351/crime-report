package com.crime_report.modules.reportCase.service;

import java.io.IOException;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import com.crime_report.modules.auth.domain.CurrentUser;

/**
 * In-memory registry of open SSE connections, single-instance deployment (no
 * multi-instance fan-out — this app runs as one backend-api container today).
 * Not {@code @Profile("!test")}-restricted: {@link com.crime_report.modules.reportCase.controller.LiveNotificationController}
 * depends on this bean unconditionally, so excluding it here would break controller wiring in any
 * full-Spring-context test. The {@code @Scheduled} heartbeat below is harmless in test profile —
 * {@code @EnableScheduling} itself is only active via {@code KafkaConfig}'s {@code @Profile("!test")},
 * so the scheduling infrastructure never actually runs it there.
 */
@Component
public class LiveNotificationRegistry {

	private static final Logger log = LoggerFactory.getLogger(LiveNotificationRegistry.class);
	private static final String EVENT_NAME = "case-event";
	// The deployed frontend nginx proxy defaults to a 60s idle read timeout with no override
	// (frontend/nginx.conf) — without a periodic keep-alive, any 60s gap between real events
	// silently drops the connection. 20s gives comfortable margin under that limit.
	private static final long HEARTBEAT_INTERVAL_MILLIS = 20_000L;

	private final Map<String, LiveNotificationSession> sessions = new ConcurrentHashMap<>();

	public SseEmitter register(CurrentUser user, long timeoutMillis) {
		String sessionId = UUID.randomUUID().toString();
		SseEmitter emitter = new SseEmitter(timeoutMillis);
		var session = new LiveNotificationSession(sessionId, emitter, user.hasScopeAll(), user.jurisdictions());
		sessions.put(sessionId, session);

		emitter.onCompletion(() -> sessions.remove(sessionId));
		emitter.onTimeout(() -> sessions.remove(sessionId));
		emitter.onError(ex -> sessions.remove(sessionId));

		return emitter;
	}

	public void broadcast(String provinceCode, String wardCode, String payload) {
		for (Map.Entry<String, LiveNotificationSession> entry : sessions.entrySet()) {
			LiveNotificationSession session = entry.getValue();
			if (!session.isInterestedIn(provinceCode, wardCode)) {
				continue;
			}
			send(entry.getKey(), session, SseEmitter.event().name(EVENT_NAME).data(payload));
		}
	}

	@Scheduled(fixedRate = HEARTBEAT_INTERVAL_MILLIS)
	void sendHeartbeat() {
		for (Map.Entry<String, LiveNotificationSession> entry : sessions.entrySet()) {
			send(entry.getKey(), entry.getValue(), SseEmitter.event().comment("keep-alive"));
		}
	}

	private void send(String sessionId, LiveNotificationSession session, SseEmitter.SseEventBuilder event) {
		try {
			session.emitter().send(event);
		}
		catch (IOException | IllegalStateException ex) {
			// IOException: client disconnected mid-send. IllegalStateException: the emitter
			// already completed/errored (e.g. a completion callback racing this send) —
			// either way the session is dead and must not break delivery to everyone else.
			log.debug("Removing dead live-notification session {}", sessionId);
			sessions.remove(sessionId);
		}
	}

	int openSessionCount() {
		return sessions.size();
	}
}
