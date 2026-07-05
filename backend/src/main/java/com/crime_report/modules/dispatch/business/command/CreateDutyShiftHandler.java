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

import java.time.Instant;
import java.util.UUID;

@Service
public class CreateDutyShiftHandler {

	private final CurrentUserService currentUserService;
	private final PoliceUnitJdbcRepository policeUnitRepository;
	private final DutyShiftAccessPolicy dutyShiftAccessPolicy;
	private final DutyShiftJdbcRepository dutyShiftRepository;

	public CreateDutyShiftHandler(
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
	public DutyShiftResponse handle(CreateDutyShiftCommand command) {
		var user = currentUserService.requireCurrentUser();
		var unit = policeUnitRepository.requireById(command.unitId());
		dutyShiftAccessPolicy.requireCanManageUnitShifts(user, unit);
		DutyShiftValidation.requireValidRole(command.roleOnDuty());
		DutyShiftValidation.requireValidTimeRange(command.startsAt(), command.endsAt());
		DutyShiftValidation.requireOfficerInUnit(dutyShiftRepository, command.userId(), command.unitId());
		DutyShiftValidation.requireNoOverlap(
				dutyShiftRepository, command.userId(), null, command.startsAt(), command.endsAt());
		UUID shiftId = UUID.randomUUID();
		Instant now = Instant.now();
		dutyShiftRepository.insert(
				shiftId,
				command.userId(),
				command.unitId(),
				command.roleOnDuty(),
				unit.provinceCode(),
				unit.wardCode(),
				command.startsAt(),
				command.endsAt(),
				now);
		return DutyShiftResponse.from(dutyShiftRepository.requireById(shiftId));
	}
}
