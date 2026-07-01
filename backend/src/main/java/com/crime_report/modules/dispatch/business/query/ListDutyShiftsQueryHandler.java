package com.crime_report.modules.dispatch.business.query;

import com.crime_report.modules.auth.domain.CurrentUser;
import com.crime_report.modules.auth.service.CurrentUserService;
import com.crime_report.modules.dispatch.docentities.repository.DutyShiftJdbcRepository;
import com.crime_report.modules.dispatch.domain.DutyShiftListFilter;
import com.crime_report.modules.dispatch.domain.DutyShiftRow;
import com.crime_report.modules.dispatch.service.DutyShiftAccessPolicy;
import com.crime_report.modules.dispatch.webModels.DutyShiftResponse;
import com.crime_report.modules.reportCase.docEntities.repository.PoliceUnitJdbcRepository;
import com.crime_report.modules.reportCase.domain.PoliceUnitRow;
import com.crime_report.shared.exception.DutyShiftErrors;
import com.crime_report.shared.exception.Errors;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class ListDutyShiftsQueryHandler {

	private final CurrentUserService currentUserService;
	private final PoliceUnitJdbcRepository policeUnitRepository;
	private final DutyShiftAccessPolicy dutyShiftAccessPolicy;
	private final DutyShiftJdbcRepository dutyShiftRepository;

	public ListDutyShiftsQueryHandler(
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
	public List<DutyShiftResponse> handle(ListDutyShiftsQuery query) {
		CurrentUser user = currentUserService.requireCurrentUser();
		if (query.unitId() == null && query.userId() == null) {
			throw Errors.badRequest(DutyShiftErrors.DUTY_SHIFT_FILTER_REQUIRED);
		}
		if (query.unitId() != null) {
			PoliceUnitRow unit = policeUnitRepository.requireById(query.unitId());
			dutyShiftAccessPolicy.requireCanViewUnitShifts(user, unit);
		}
		List<DutyShiftRow> rows = dutyShiftRepository.list(toFilter(query));
		if (query.unitId() == null) {
			rows = rows.stream()
					.filter(row -> canViewUnit(user, row.unitId()))
					.toList();
		}
		return rows.stream().map(DutyShiftResponse::from).toList();
	}

	private boolean canViewUnit(CurrentUser user, UUID unitId) {
		return policeUnitRepository.findById(unitId)
				.map(unit -> dutyShiftAccessPolicy.canViewUnitShifts(user, unit))
				.orElse(false);
	}

	private static DutyShiftListFilter toFilter(ListDutyShiftsQuery query) {
		return new DutyShiftListFilter(
				query.unitId(),
				query.userId(),
				query.from(),
				query.to(),
				query.activeOnly(),
				query.at());
	}
}
