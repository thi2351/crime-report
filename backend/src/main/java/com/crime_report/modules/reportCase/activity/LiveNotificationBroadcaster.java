package com.crime_report.modules.reportCase.activity;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import com.crime_report.modules.reportCase.activity.CaseEvent;

/** Decides whether a case event may be pushed live, and to which jurisdiction. */
@Component
public class LiveNotificationBroadcaster {

	private static final Logger log = LoggerFactory.getLogger(LiveNotificationBroadcaster.class);

	private final LiveNotificationRegistry registry;

	public LiveNotificationBroadcaster(LiveNotificationRegistry registry) {
		this.registry = registry;
	}

	public void broadcast(CaseEvent event, String provinceCode, String wardCode, String envelope) {
		// Mirrors CaseEventQueryService.getCaseTimeline's existing filter — events not visible to
		// the case team must not be pushed live either, or the SSE channel would leak them past the
		// same restriction the REST timeline endpoint already enforces.
		if (!event.visibleToCaseTeam()) {
			return;
		}
		if (provinceCode == null) {
			// Can't jurisdiction-scope without it; skip rather than broadcast unscoped to everyone.
			log.warn("Dropping case event {} from live push: case has no provinceCode", event.id());
			return;
		}
		registry.broadcast(provinceCode, wardCode, envelope);
	}
}
