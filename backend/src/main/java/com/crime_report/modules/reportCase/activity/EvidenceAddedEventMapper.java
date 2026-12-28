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
import static com.crime_report.modules.reportCase.activity.CaseEventMapperSupport.stringValue;

@Component
public class EvidenceAddedEventMapper implements CaseEventViewMapper {

	@Override
	public String supportedEventType() {
		return CaseActivityEventType.EVIDENCE_ADDED.name();
	}

	@Override
	public CaseEventView toView(CaseEvent event) {
		Map<String, Object> payload = payload(event);
		String fileName = stringValue(payload, "evidenceFileName");
		if (fileName == null) {
			fileName = stringValue(payload, "subjectLabel");
		}
		Boolean visibleToCitizen = payload.get("visibleToCitizen") instanceof Boolean b ? b : null;
		String visibility = visibleToCitizen == null
				? null
				: visibleToCitizen ? "Công khai với người báo" : "Nội bộ";
		return baseView(
				event,
				"Thêm bằng chứng",
				event.actorLabel() + " thêm bằng chứng mới",
				"evidence",
				details(
						detail("Tên tệp", fileName),
						detail("Hiển thị", visibility)));
	}
}
