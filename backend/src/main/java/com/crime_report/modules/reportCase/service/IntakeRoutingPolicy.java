package com.crime_report.modules.reportCase.service;

import java.util.Optional;
import java.util.UUID;

import org.springframework.stereotype.Service;

import com.crime_report.modules.dispatch.domain.DispatchAuditReason;
import com.crime_report.modules.reportCase.docEntities.repository.PoliceUnitJdbcRepository;
import com.crime_report.modules.reportCase.domain.ReportCaseRow;
import com.crime_report.modules.urgencyscoring.domain.UrgencyAnswerMaps;
import com.crime_report.modules.urgencyscoring.domain.UrgencyLevel;

@Service
public class IntakeRoutingPolicy {

	private final PoliceUnitJdbcRepository policeUnitRepository;

	public IntakeRoutingPolicy(PoliceUnitJdbcRepository policeUnitRepository) {
		this.policeUnitRepository = policeUnitRepository;
	}

	public Optional<IntakeRouteDecision> resolve(ReportCaseRow caseRow) {
		if (shouldEscalateToProvince(caseRow)) {
			var provincial = policeUnitRepository.findProvincialUnit(caseRow.provinceCode());
			if (provincial.isPresent()) {
				return Optional.of(new IntakeRouteDecision(
						provincial.get().id(),
						DispatchAuditReason.URGENCY_PROVINCIAL_ESCALATION));
			}
			var wardFallback = policeUnitRepository.findActiveWardGeneralPoliceUnit(
					caseRow.provinceCode(),
					caseRow.wardCode());
			if (wardFallback.isPresent()) {
				return Optional.of(new IntakeRouteDecision(
						wardFallback.get().id(),
						DispatchAuditReason.NO_PROVINCIAL_UNIT));
			}
			return Optional.empty();
		}

		return policeUnitRepository.findActiveWardGeneralPoliceUnit(
						caseRow.provinceCode(),
						caseRow.wardCode())
				.map(unit -> new IntakeRouteDecision(unit.id(), null));
	}

	private static boolean shouldEscalateToProvince(ReportCaseRow caseRow) {
		return UrgencyLevel.CRITICAL.name().equals(caseRow.urgencyLevel())
				&& UrgencyAnswerMaps.isHappeningNow(caseRow.urgencyAnswersJson(), caseRow.isHappeningNow());
	}

	public record IntakeRouteDecision(UUID targetUnitId, DispatchAuditReason auditReason) {
	}
}
