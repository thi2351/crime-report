package com.crime_report.modules.reportCase.service.caseevent;

import com.crime_report.modules.reportCase.domain.CaseActivityEventType;
import com.crime_report.modules.reportCase.domain.CaseEvent;
import com.crime_report.modules.reportCase.webModels.CaseEventView;
import org.springframework.stereotype.Component;

import java.util.Map;

import static com.crime_report.modules.reportCase.service.caseevent.CaseEventMapperSupport.baseView;
import static com.crime_report.modules.reportCase.service.caseevent.CaseEventMapperSupport.detail;
import static com.crime_report.modules.reportCase.service.caseevent.CaseEventMapperSupport.details;
import static com.crime_report.modules.reportCase.service.caseevent.CaseEventMapperSupport.payload;

@Component
public class NoteUpdatedEventMapper implements CaseEventViewMapper {

	@Override
	public String supportedEventType() {
		return CaseActivityEventType.NOTE_UPDATED.name();
	}

	@Override
	public CaseEventView toView(CaseEvent event) {
		Map<String, Object> payload = payload(event);
		Object fromVersion = payload.get("fromVersion");
		Object toVersion = payload.get("toVersion");
		String versionTransition = fromVersion != null && toVersion != null
				? fromVersion + " → " + toVersion
				: null;
		return baseView(
				event,
				"Cập nhật ghi chú",
				event.actorLabel() + " cập nhật ghi chú nội bộ",
				"edit",
				details(
						detail("Phiên bản", versionTransition),
						detail("noteId", payload.get("noteId")),
						detail("fromVersion", fromVersion),
						detail("toVersion", toVersion)));
	}
}
