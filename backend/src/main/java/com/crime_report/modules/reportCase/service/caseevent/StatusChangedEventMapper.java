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
import static com.crime_report.modules.reportCase.service.caseevent.CaseEventMapperSupport.statusLabel;
import static com.crime_report.modules.reportCase.service.caseevent.CaseEventMapperSupport.stringValue;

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
