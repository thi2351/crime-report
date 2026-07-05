package com.crime_report.modules.dispatch.business.command;

import com.crime_report.modules.auth.service.CurrentUserService;
import com.crime_report.modules.dispatch.docentities.repository.DutyShiftJdbcRepository;
import com.crime_report.modules.dispatch.service.DutyShiftAccessPolicy;
import com.crime_report.modules.reportCase.docEntities.repository.PoliceUnitJdbcRepository;
import com.crime_report.shared.exception.DutyShiftErrors;
import com.crime_report.shared.exception.Errors;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DeleteDutyShiftHandler {

	private final CurrentUserService currentUserService;
	private final PoliceUnitJdbcRepository policeUnitRepository;
	private final DutyShiftAccessPolicy dutyShiftAccessPolicy;
	private final DutyShiftJdbcRepository dutyShiftRepository;

	public DeleteDutyShiftHandler(
			CurrentUserService currentUserService,
			PoliceUnitJdbcRepository policeUnitRepository,
			DutyShiftAccessPolicy dutyShiftAccessPolicy,
			DutyShiftJdbcRepository dutyShiftRepository) {
		this.currentUserService = currentUserService;
		this.policeUnitRepository = policeUnitRepository;
		this.dutyShiftAccessPolicy = dutyShiftAccessPolicy;
		this.dutyShiftRepository = dutyShiftRepository;
	}

	@Transactional
	@PreAuthorize("hasAuthority('unit_shift:modify')")
	public void handle(DeleteDutyShiftCommand command) {
		var user = currentUserService.requireCurrentUser();
		var shift = dutyShiftRepository.requireById(command.shiftId());
		var unit = policeUnitRepository.requireById(shift.unitId());
		dutyShiftAccessPolicy.requireCanManageUnitShifts(user, unit);
		if (dutyShiftRepository.isReferencedByAudit(command.shiftId())) {
			throw Errors.conflict(DutyShiftErrors.DUTY_SHIFT_REFERENCED_BY_AUDIT);
		}
		dutyShiftRepository.deleteById(command.shiftId());
	}
}
