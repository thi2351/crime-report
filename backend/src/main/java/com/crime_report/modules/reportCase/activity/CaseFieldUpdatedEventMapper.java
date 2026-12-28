package com.crime_report.modules.reportCase.activity;

import com.crime_report.modules.reportCase.activity.CaseActivityEventType;
import com.crime_report.modules.reportCase.activity.CaseActivitySubjectType;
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
