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
import static com.crime_report.modules.reportCase.activity.CaseEventMapperSupport.statusLabel;
import static com.crime_report.modules.reportCase.activity.CaseEventMapperSupport.stringValue;

@Component
public class StatusChangedEventMapper implements CaseEventViewMapper {

	@Override
	public String supportedEventType() {
		return CaseActivityEventType.STATUS_CHANGED.name();
	}

	@Override
	public CaseEventView toView(CaseEvent event) {
		Map<String, Object> payload = payload(event);
		String fromCode = stringValue(payload, "fromStatus");
		String toCode = stringValue(payload, "toStatus");
		String fromStatus = statusLabel(fromCode);
		String toStatus = statusLabel(toCode);
		String reason = stringValue(payload, "reason");
		String description = fromStatus == null
				? "Trạng thái hồ sơ: " + toStatus
				: "Trạng thái thay đổi từ " + fromStatus + " sang " + toStatus;
		return baseView(
				event,
				"Đổi trạng thái",
				description,
				"status-change",
				details(
						detail("Từ", fromStatus),
						detail("Sang", toStatus),
						detail("Lý do", reason)))
				.withStatusCodes(fromCode, toCode);
	}
}
