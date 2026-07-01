package com.crime_report.modules.dispatch.business.command;

import com.crime_report.modules.auth.service.CurrentUserService;
import com.crime_report.modules.dispatch.docentities.repository.DutyShiftJdbcRepository;
import com.crime_report.modules.dispatch.service.DutyShiftAccessPolicy;
import com.crime_report.modules.dispatch.service.DutyShiftValidation;
import com.crime_report.modules.dispatch.webModels.DutyShiftResponse;
import com.crime_report.modules.reportCase.docEntities.repository.PoliceUnitJdbcRepository;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UpdateDutyShiftHandler {

	private final CurrentUserService currentUserService;
	private final PoliceUnitJdbcRepository policeUnitRepository;
	private final DutyShiftAccessPolicy dutyShiftAccessPolicy;
	private final DutyShiftJdbcRepository dutyShiftRepository;

	public UpdateDutyShiftHandler(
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
	public DutyShiftResponse handle(UpdateDutyShiftCommand command) {
		var user = currentUserService.requireCurrentUser();
		var shift = dutyShiftRepository.requireById(command.shiftId());
		var unit = policeUnitRepository.requireById(shift.unitId());
		dutyShiftAccessPolicy.requireCanManageUnitShifts(user, unit);
		DutyShiftValidation.requireValidTimeRange(command.startsAt(), command.endsAt());
		DutyShiftValidation.requireNoOverlap(
				dutyShiftRepository, shift.userId(), shift.id(), command.startsAt(), command.endsAt());
		dutyShiftRepository.updateTimes(command.shiftId(), command.startsAt(), command.endsAt());
		return DutyShiftResponse.from(dutyShiftRepository.requireById(command.shiftId()));
	}
}
