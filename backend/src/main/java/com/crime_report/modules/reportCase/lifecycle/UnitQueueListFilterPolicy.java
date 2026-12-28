package com.crime_report.modules.reportCase.lifecycle;

import com.crime_report.modules.auth.domain.CurrentUser;
import com.crime_report.modules.auth.domain.Jurisdiction;
import com.crime_report.modules.dispatch.docentities.repository.DispatchQueryRepository;
import com.crime_report.modules.dispatch.domain.ActiveDutyShift;
import com.crime_report.modules.reportCase.lifecycle.UnitQueuePhase;
import com.crime_report.shared.exception.Errors;
import com.crime_report.shared.exception.ReportCaseErrors;
import org.springframework.stereotype.Component;
import java.util.Optional;
import java.util.UUID;

@Component
public class UnitQueueListFilterPolicy {

	private final DispatchQueryRepository dispatchQueryRepository;

	public UnitQueueListFilterPolicy(DispatchQueryRepository dispatchQueryRepository) {
		this.dispatchQueryRepository = dispatchQueryRepository;
	}

	public UUID resolveQueueUnitId(CurrentUser user, UnitQueuePhase phase) {
		Optional<ActiveDutyShift> shift = dispatchQueryRepository.findActiveShiftForUser(
				user.id(), phase.expectedDutyRole());
		if (shift.isPresent()) {
			return shift.get().unitId();
		}
		for (Jurisdiction jurisdiction : user.jurisdictions()) {
			if (jurisdiction.unitId() != null) {
				return jurisdiction.unitId();
			}
		}
		throw Errors.forbidden(ReportCaseErrors.UNIT_QUEUE_UNIT_NOT_RESOLVED);
	}
}
