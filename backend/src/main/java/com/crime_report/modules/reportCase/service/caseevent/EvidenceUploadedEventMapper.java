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
import static com.crime_report.modules.reportCase.service.caseevent.CaseEventMapperSupport.stringValue;

@Component
public class EvidenceUploadedEventMapper implements CaseEventViewMapper {

	@Override
	public String supportedEventType() {
		return CaseActivityEventType.EVIDENCE_UPLOADED.name();
	}

	@Override
	public CaseEventView toView(CaseEvent event) {
		Map<String, Object> payload = payload(event);
		String fileName = stringValue(payload, "evidenceFileName");
		if (fileName == null) {
			fileName = stringValue(payload, "subjectLabel");
		}
		return baseView(
				event,
				"Tải lên bằng chứng",
				event.actorLabel() + " tải lên bằng chứng mới",
				"evidence",
				details(detail("Tên tệp", fileName)));
	}
}
