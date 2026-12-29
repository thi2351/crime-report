package com.crime_report.modules.reportCase.activity;

import com.crime_report.modules.reportCase.activity.CaseActivityEventType;
import com.crime_report.modules.reportCase.activity.CaseEvent;
import com.crime_report.modules.reportCase.activity.CaseEventView;
import org.springframework.stereotype.Component;
import java.util.Map;
import static com.crime_report.modules.reportCase.activity.CaseEventMapperSupport.baseView;
import static com.crime_report.modules.reportCase.activity.CaseEventMapperSupport.detail;
import static com.crime_report.modules.reportCase.activity.CaseEventMapperSupport.details;
import static com.crime_report.modules.reportCase.activity.CaseEventMapperSupport.payload;

@Component
public class NoteCreatedEventMapper implements CaseEventViewMapper {

	@Override
	public String supportedEventType() {
		return CaseActivityEventType.NOTE_CREATED.name();
	}

	@Override
	public CaseEventView toView(CaseEvent event) {
		Map<String, Object> payload = payload(event);
		return baseView(
				event,
				"Tạo ghi chú",
				event.actorLabel() + " tạo ghi chú nội bộ",
				"edit",
				details(detail("noteId", payload.get("noteId"))));
	}
}
