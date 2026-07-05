package com.crime_report.modules.reportCase.service.caseevent;

import com.crime_report.modules.reportCase.domain.CaseActivityEventType;
import com.crime_report.modules.reportCase.domain.CaseActivitySubjectType;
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
public class CaseFieldUpdatedEventMapper implements CaseEventViewMapper {

	@Override
	public String supportedEventType() {
		return CaseActivityEventType.CASE_FIELD_UPDATED.name();
	}

	@Override
	public CaseEventView toView(CaseEvent event) {
		Map<String, Object> payload = payload(event);
		String subjectType = stringValue(payload, "subjectType");
		String subjectLabel = subjectLabel(subjectType);
		return baseView(
				event,
				"Cập nhật hồ sơ",
				event.actorLabel() + " cập nhật " + subjectLabel,
				"edit",
				details(
						detail("Trường", subjectLabel),
						detail("Giá trị", stringValue(payload, "subjectLabel"))));
	}

	private static String subjectLabel(String subjectType) {
		if (subjectType == null) {
			return "thông tin";
		}
		try {
			return switch (CaseActivitySubjectType.valueOf(subjectType)) {
				case EVIDENCE -> "bằng chứng";
				case DESCRIPTION -> "mô tả";
				case LOCATION -> "địa điểm";
			};
		} catch (IllegalArgumentException ex) {
			return subjectType;
		}
	}
}
