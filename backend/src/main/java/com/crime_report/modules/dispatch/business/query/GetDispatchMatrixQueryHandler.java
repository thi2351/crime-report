package com.crime_report.modules.dispatch.business.query;

import com.crime_report.modules.auth.service.CurrentUserService;
import com.crime_report.modules.dispatch.docentities.repository.DutyShiftJdbcRepository;
import com.crime_report.modules.dispatch.service.DutyShiftAccessPolicy;
import com.crime_report.modules.dispatch.webModels.DispatchMatrixOfficerResponse;
import com.crime_report.modules.dispatch.webModels.DispatchMatrixResponse;
import com.crime_report.modules.reportCase.docEntities.repository.PoliceUnitJdbcRepository;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

@Service
public class GetDispatchMatrixQueryHandler {

	private final CurrentUserService currentUserService;
	private final PoliceUnitJdbcRepository policeUnitRepository;
	private final DutyShiftAccessPolicy dutyShiftAccessPolicy;
	private final DutyShiftJdbcRepository dutyShiftRepository;

	public GetDispatchMatrixQueryHandler(
			CurrentUserService currentUserService,
			PoliceUnitJdbcRepository policeUnitRepository,
			DutyShiftAccessPolicy dutyShiftAccessPolicy,
			DutyShiftJdbcRepository dutyShiftRepository) {
		this.currentUserService = currentUserService;
		this.policeUnitRepository = policeUnitRepository;
		this.dutyShiftAccessPolicy = dutyShiftAccessPolicy;
		this.dutyShiftRepository = dutyShiftRepository;
	}

	@Transactional(readOnly = true)
	@PreAuthorize("hasAuthority('unit_shift:read')")
	public DispatchMatrixResponse handle(GetDispatchMatrixQuery query) {
		var user = currentUserService.requireCurrentUser();
		var unit = policeUnitRepository.requireById(query.unitId());
		dutyShiftAccessPolicy.requireCanViewUnitShifts(user, unit);
		Instant at = query.at() != null ? query.at() : Instant.now();
		List<DispatchMatrixOfficerResponse> officers = dutyShiftRepository.listActiveAtUnit(query.unitId(), at).stream()
				.map(DispatchMatrixOfficerResponse::from)
				.toList();
		return new DispatchMatrixResponse(unit.id(), unit.name(), at, officers);
	}
}
