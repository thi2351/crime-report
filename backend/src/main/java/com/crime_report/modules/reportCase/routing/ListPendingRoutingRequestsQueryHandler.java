package com.crime_report.modules.reportCase.routing;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.crime_report.modules.auth.domain.ScopeLevel;
import com.crime_report.modules.auth.service.CurrentUserService;
import com.crime_report.modules.reportCase.routing.CaseRoutingRequestJdbcRepository;
import com.crime_report.modules.reportCase.routing.CaseRoutingRequestRow;
import com.crime_report.modules.reportCase.routing.RoutingRequestStatus;
import com.crime_report.modules.reportCase.routing.CaseRoutingPolicy;
import com.crime_report.modules.reportCase.routing.PendingRoutingRequestResponse;

@Service
public class ListPendingRoutingRequestsQueryHandler {

	private final CaseRoutingRequestJdbcRepository routingRequestRepository;
	private final CurrentUserService currentUserService;
	private final CaseRoutingPolicy routingPolicy;

	public ListPendingRoutingRequestsQueryHandler(
			CaseRoutingRequestJdbcRepository routingRequestRepository,
			CurrentUserService currentUserService,
			CaseRoutingPolicy routingPolicy) {
		this.routingRequestRepository = routingRequestRepository;
		this.currentUserService = currentUserService;
		this.routingPolicy = routingPolicy;
	}

	@Transactional(readOnly = true)
	public List<PendingRoutingRequestResponse> handle(RoutingRequestStatus status) {
		if (status != RoutingRequestStatus.PENDING) {
			return List.of();
		}
		var user = currentUserService.requireCurrentUser();

		List<CaseRoutingRequestRow> candidates;
		if (user.hasScopeAll()) {
			candidates = routingRequestRepository.listAllPending();
		}
		else {
			var merged = new LinkedHashMap<UUID, CaseRoutingRequestRow>();
			List<UUID> targetUnitIds = new ArrayList<>();
			List<String> provinceCodes = new ArrayList<>();
			for (var jurisdiction : user.jurisdictions()) {
				if (jurisdiction.unitId() != null) {
					targetUnitIds.add(jurisdiction.unitId());
				}
				if (ScopeLevel.is(jurisdiction.scopeLevel(), ScopeLevel.PROVINCE)
						|| ScopeLevel.is(jurisdiction.scopeLevel(), ScopeLevel.ALL)) {
					if (jurisdiction.provinceCode() != null && !jurisdiction.provinceCode().isBlank()) {
						provinceCodes.add(jurisdiction.provinceCode());
					}
				}
			}

			for (var row : routingRequestRepository.listPendingForTargetUnits(targetUnitIds)) {
				merged.put(row.id(), row);
			}
			for (var row : routingRequestRepository.listPendingEscalationsForProvinces(
					provinceCodes.stream().distinct().toList())) {
				merged.put(row.id(), row);
			}
			candidates = new ArrayList<>(merged.values());
		}

		return candidates.stream()
				.filter(row -> routingPolicy.isTargetUnit(user, row))
				.map(PendingRoutingRequestResponse::from)
				.toList();
	}
}
