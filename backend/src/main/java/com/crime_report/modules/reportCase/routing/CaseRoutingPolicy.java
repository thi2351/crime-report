package com.crime_report.modules.reportCase.routing;

import com.crime_report.shared.exception.RoutingErrors;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Component;
import com.crime_report.modules.auth.domain.CurrentUser;
import com.crime_report.modules.auth.domain.Jurisdiction;
import com.crime_report.modules.dispatch.domain.DispatchAuditReason;
import com.crime_report.modules.reportCase.routing.CaseRoutingRequestRow;
import com.crime_report.modules.reportCase.lifecycle.InternalCaseStatus;
import com.crime_report.modules.reportCase.unit.PoliceUnitRow;
import com.crime_report.modules.reportCase.lifecycle.ReportCaseRow;
import com.crime_report.modules.reportCase.routing.RoutingType;
import com.crime_report.shared.exception.Errors;

/**
 * Unit-to-unit routing rules for officer-initiated reroute (story 10.12).
 * <p>
 * Clients send only {@code targetUnitId}; {@link RoutingType} is derived from
 * {@code fromUnit} → {@code toUnit} (ward → ward = TRANSFER, → provincial = ESCALATE).
 * <ul>
 *   <li>TRANSFER — {@link InternalCaseStatus#VERIFYING} only (duty officer, ward to ward)</li>
 *   <li>ESCALATE — {@link InternalCaseStatus#VERIFYING} or
 *       {@link InternalCaseStatus#TRANSFERRED_TO_INVESTIGATION} (up to provincial command)</li>
 * </ul>
 * Investigation handoff uses {@link InitiateInvestigationHandoffHandler} and
 * {@link RoutingType#INVESTIGATION} — not ward TRANSFER/ESCALATE classification.
 */
@Component
public class CaseRoutingPolicy {

	public record RoutingTarget(PoliceUnitRow unit, RoutingType routingType) {
	}

	public List<RoutingTarget> listTargetsForCase(
			ReportCaseRow caseRow,
			PoliceUnitRow fromUnit,
			List<PoliceUnitRow> wardTargets,
			PoliceUnitRow provincialUnit) {
		List<RoutingTarget> targets = new ArrayList<>();
		if (allowsTransfer(caseRow.internalStatus())) {
			for (PoliceUnitRow ward : wardTargets) {
				targets.add(new RoutingTarget(ward, RoutingType.TRANSFER));
			}
		}
		if (canEscalate(fromUnit, caseRow) && provincialUnit != null) {
			targets.add(new RoutingTarget(provincialUnit, RoutingType.ESCALATE));
		}
		return targets;
	}

	public void requireRoutingAllowed(RoutingType routingType, InternalCaseStatus status) {
		if (routingType == RoutingType.INVESTIGATION) {
			if (status != InternalCaseStatus.VERIFYING) {
				throw Errors.badRequest(RoutingErrors.ROUTING_INVALID_STATUS);
			}
			return;
		}
		if (routingType == RoutingType.ESCALATE) {
			if (!allowsEscalate(status)) {
				throw Errors.badRequest(RoutingErrors.ROUTING_INVALID_STATUS);
			}
			return;
		}
		if (!allowsTransfer(status)) {
			throw Errors.badRequest(RoutingErrors.ROUTING_INVALID_STATUS);
		}
	}

	public void requireRoutingAllowed(RoutingType routingType, ReportCaseRow caseRow) {
		requireRoutingAllowed(routingType, caseRow.internalStatus());
	}

	public void requireRoutingAllowed(CaseRoutingRequestRow pendingRequest) {
		requireRoutingAllowed(pendingRequest.routingType(), pendingRequest.caseStatusBefore());
	}

	public InternalCaseStatus caseStatusAfterAccept(
			RoutingType routingType, InternalCaseStatus statusBeforePending) {
		if (routingType == RoutingType.INVESTIGATION) {
			return InternalCaseStatus.TRANSFERRED_TO_INVESTIGATION;
		}
		return routingType == RoutingType.TRANSFER
				? InternalCaseStatus.VERIFYING
				: statusBeforePending;
	}

	public boolean allowsTransfer(InternalCaseStatus status) {
		return status == InternalCaseStatus.VERIFYING;
	}

	public boolean allowsEscalate(InternalCaseStatus status) {
		return status == InternalCaseStatus.VERIFYING
				|| status == InternalCaseStatus.TRANSFERRED_TO_INVESTIGATION;
	}

	public boolean canEscalate(PoliceUnitRow fromUnit, ReportCaseRow caseRow) {
		if (!allowsEscalate(caseRow.internalStatus())) {
			return false;
		}
		if (caseRow.internalStatus() == InternalCaseStatus.VERIFYING) {
			return isWardUnit(fromUnit);
		}
		return isWardUnit(fromUnit) || isProvincialUnit(fromUnit);
	}

	public RoutingType classify(PoliceUnitRow fromUnit, PoliceUnitRow toUnit, ReportCaseRow caseRow) {
		requireValidTarget(fromUnit, toUnit, caseRow);
		if (isProvincialUnit(toUnit)) {
			if (!canEscalate(fromUnit, caseRow)) {
				throw Errors.badRequest(RoutingErrors.INVALID_ROUTING_TARGET);
			}
			requireRoutingAllowed(RoutingType.ESCALATE, caseRow);
			return RoutingType.ESCALATE;
		}
		requireRoutingAllowed(RoutingType.TRANSFER, caseRow);
		return RoutingType.TRANSFER;
	}

	public void requireValidTarget(PoliceUnitRow fromUnit, PoliceUnitRow toUnit, ReportCaseRow caseRow) {
		if (fromUnit == null || toUnit == null) {
			throw Errors.badRequest(RoutingErrors.INVALID_ROUTING_TARGET);
		}
		if (fromUnit.id().equals(toUnit.id())) {
			throw Errors.badRequest(RoutingErrors.INVALID_ROUTING_TARGET);
		}
		if (!caseRow.provinceCode().equals(fromUnit.provinceCode())
				|| !caseRow.provinceCode().equals(toUnit.provinceCode())) {
			throw Errors.badRequest(RoutingErrors.INVALID_ROUTING_TARGET);
		}
		if (isProvincialUnit(fromUnit) && !allowsEscalate(caseRow.internalStatus())) {
			throw Errors.badRequest(RoutingErrors.INVALID_ROUTING_TARGET);
		}
		if (isProvincialUnit(toUnit)) {
			return;
		}
		if (!isWardUnit(toUnit)) {
			throw Errors.badRequest(RoutingErrors.INVALID_ROUTING_TARGET);
		}
	}

	public boolean isEscalation(RoutingType routingType) {
		return routingType == RoutingType.ESCALATE;
	}

	public boolean isInvestigationHandoff(RoutingType routingType) {
		return routingType == RoutingType.INVESTIGATION;
	}

	public String acceptAuditReason(RoutingType routingType) {
		if (isInvestigationHandoff(routingType)) {
			return DispatchAuditReason.INVESTIGATION_HANDOFF_ACCEPTED.name();
		}
		return isEscalation(routingType)
				? DispatchAuditReason.ESCALATE_ACCEPTED.name()
				: DispatchAuditReason.TRANSFER_ACCEPTED.name();
	}

	public String rejectAuditReason(RoutingType routingType) {
		if (isInvestigationHandoff(routingType)) {
			return DispatchAuditReason.INVESTIGATION_HANDOFF_REJECTED.name();
		}
		return isEscalation(routingType)
				? DispatchAuditReason.ESCALATE_REJECTED.name()
				: DispatchAuditReason.TRANSFER_REJECTED.name();
	}

	public String wardCodeOnAccept(PoliceUnitRow toUnit, RoutingType routingType) {
		return isEscalation(routingType) ? null : toUnit.wardCode();
	}

	public boolean isTargetUnit(CurrentUser user, CaseRoutingRequestRow pending) {
		if (user.hasScopeAll()) {
			return true;
		}
		if (user.jurisdictions().stream()
				.anyMatch(jurisdiction -> matchesUnit(jurisdiction, pending.toUnitId()))) {
			return true;
		}
		if (isEscalation(pending.routingType())) {
			return user.jurisdictions().stream()
					.anyMatch(jurisdiction -> matchesProvinceEscalation(jurisdiction, pending.toUnitProvinceCode()));
		}
		return false;
	}

	public void requireTargetUnit(CurrentUser user, CaseRoutingRequestRow pending) {
		if (!isTargetUnit(user, pending)) {
			throw Errors.forbidden(RoutingErrors.ROUTING_NOT_TARGET_UNIT);
		}
	}

	private static boolean matchesUnit(Jurisdiction jurisdiction, UUID unitId) {
		return unitId != null && unitId.equals(jurisdiction.unitId());
	}

	private static boolean matchesProvinceEscalation(Jurisdiction jurisdiction, String targetProvinceCode) {
		if ("ALL".equalsIgnoreCase(jurisdiction.scopeLevel())) {
			return true;
		}
		if ("PROVINCE".equalsIgnoreCase(jurisdiction.scopeLevel())) {
			return jurisdiction.provinceCode() != null
					&& targetProvinceCode != null
					&& jurisdiction.provinceCode().equals(targetProvinceCode);
		}
		return false;
	}

	private static boolean isProvincialUnit(PoliceUnitRow unit) {
		return unit.wardCode() == null || unit.wardCode().isBlank();
	}

	private static boolean isWardUnit(PoliceUnitRow unit) {
		return !isProvincialUnit(unit);
	}
}
