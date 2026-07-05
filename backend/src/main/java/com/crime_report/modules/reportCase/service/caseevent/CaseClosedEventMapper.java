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
public class CaseClosedEventMapper implements CaseEventViewMapper {

	@Override
	public String supportedEventType() {
		return CaseActivityEventType.CASE_CLOSED.name();
	}

	@Override
	public CaseEventView toView(CaseEvent event) {
		Map<String, Object> payload = payload(event);
		String closureType = stringValue(payload, "closureType");
		String sequence = stringValue(payload, "closureSequence");
		Boolean hasFile = payload.get("hasFile") instanceof Boolean b ? b : null;
		String typeLabel = closureType != null ? statusLabel(closureType) : null;
		return baseView(
				event,
				"Đóng hồ sơ",
				event.actorLabel() + " đóng hồ sơ vụ việc",
				"case-closed",
				details(
						detail("Loại đóng", typeLabel),
						detail("Phiên bản kết quả", sequence),
						detail("Có tệp đính kèm", hasFile == null ? null : (hasFile ? "Có" : "Không"))));
	}
}
