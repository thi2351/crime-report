package com.crime_report.modules.dispatch.service;

import com.crime_report.modules.auth.domain.CurrentUser;
import com.crime_report.modules.auth.domain.Jurisdiction;
import com.crime_report.modules.auth.domain.RoleCode;
import com.crime_report.modules.auth.service.JurisdictionMatcher;
import com.crime_report.modules.dispatch.docentities.repository.DispatchQueryRepository;
import com.crime_report.modules.reportCase.domain.PoliceUnitRow;
import com.crime_report.shared.exception.Errors;
import com.crime_report.shared.exception.ReportCaseErrors;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * Epic 14 — who may view or manage duty shifts for a police unit.
 * <ul>
 *   <li>ADMIN: all units (no geo check)</li>
 *   <li>COMMANDER: units in {@link JurisdictionMatcher} scope</li>
 *   <li>Unit member: home {@code unit_id} in JWT or active shift at unit (read only)</li>
 * </ul>
 */
@Component
public class DutyShiftAccessPolicy {

	private final DispatchQueryRepository dispatchQueryRepository;

	public DutyShiftAccessPolicy(DispatchQueryRepository dispatchQueryRepository) {
		this.dispatchQueryRepository = dispatchQueryRepository;
	}

	public void requireCanViewUnitShifts(CurrentUser user, PoliceUnitRow unit) {
		if (canViewUnitShifts(user, unit)) {
			return;
		}
		throw Errors.forbidden(ReportCaseErrors.JURISDICTION_DENIED);
	}

	public void requireCanManageUnitShifts(CurrentUser user, PoliceUnitRow unit) {
		if (canManageUnitShifts(user, unit)) {
			return;
		}
		throw Errors.forbidden(ReportCaseErrors.JURISDICTION_DENIED);
	}

	public boolean canViewUnitShifts(CurrentUser user, PoliceUnitRow unit) {
		if (user.hasRole(RoleCode.ADMIN)) {
			return true;
		}
		if (user.hasRole(RoleCode.COMMANDER) && commanderInScope(user, unit)) {
			return true;
		}
		return isUnitMember(user, unit.id());
	}

	public boolean canManageUnitShifts(CurrentUser user, PoliceUnitRow unit) {
		if (user.hasRole(RoleCode.ADMIN)) {
			return true;
		}
		return user.hasRole(RoleCode.COMMANDER) && commanderInScope(user, unit);
	}

	public boolean isUnitMember(CurrentUser user, UUID unitId) {
		for (Jurisdiction jurisdiction : user.jurisdictions()) {
			if (unitId.equals(jurisdiction.unitId())) {
				return true;
			}
		}
		return dispatchQueryRepository.findActiveShiftForUser(user.id())
				.map(shift -> unitId.equals(shift.unitId()))
				.orElse(false);
	}

	private boolean commanderInScope(CurrentUser user, PoliceUnitRow unit) {
		return user.jurisdictions().stream()
				.anyMatch(j -> JurisdictionMatcher.matches(
						j, unit.provinceCode(), unit.wardCode()));
	}
}
