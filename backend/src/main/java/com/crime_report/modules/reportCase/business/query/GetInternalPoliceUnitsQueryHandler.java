package com.crime_report.modules.reportCase.business.query;

import com.crime_report.modules.auth.domain.CurrentUser;
import com.crime_report.modules.auth.domain.Jurisdiction;
import com.crime_report.modules.auth.service.CurrentUserService;
import com.crime_report.modules.reportCase.docEntities.repository.PoliceUnitJdbcRepository;
import com.crime_report.modules.reportCase.domain.PoliceUnitRow;
import com.crime_report.modules.reportCase.service.InternalReportCaseLocationFilterPolicy;
import com.crime_report.modules.reportCase.webModels.PoliceUnitSummaryResponse;
import com.crime_report.shared.exception.Errors;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class GetInternalPoliceUnitsQueryHandler {

	private final PoliceUnitJdbcRepository policeUnitRepository;
	private final CurrentUserService currentUserService;
	private final InternalReportCaseLocationFilterPolicy locationFilterPolicy;

	public GetInternalPoliceUnitsQueryHandler(
			PoliceUnitJdbcRepository policeUnitRepository,
			CurrentUserService currentUserService,
			InternalReportCaseLocationFilterPolicy locationFilterPolicy) {
		this.policeUnitRepository = policeUnitRepository;
		this.currentUserService = currentUserService;
		this.locationFilterPolicy = locationFilterPolicy;
	}

	@PreAuthorize("hasAuthority('report_case:read')")
	public List<PoliceUnitSummaryResponse> handle(String provinceCode, String wardCode) {
		CurrentUser user = currentUserService.requireCurrentUser();
		var filter = locationFilterPolicy.validateAndNormalize(user, provinceCode, wardCode);
		List<PoliceUnitRow> units = resolveUnits(user, filter.provinceCode(), filter.wardCode());
		return units.stream().map(this::toResponse).toList();
	}

	private List<PoliceUnitRow> resolveUnits(CurrentUser user, String provinceCode, String wardCode) {
		if (provinceCode != null) {
			return policeUnitRepository.listActiveInScope(provinceCode, wardCode);
		}
		if (user.hasScopeAll()) {
			return policeUnitRepository.listAllActive();
		}
		if (user.jurisdictions().isEmpty()) {
			throw Errors.forbidden(Errors.JURISDICTION_DENIED);
		}
		Map<UUID, PoliceUnitRow> merged = new LinkedHashMap<>();
		for (Jurisdiction jurisdiction : user.jurisdictions()) {
			if ("ALL".equalsIgnoreCase(jurisdiction.scopeLevel())) {
				return policeUnitRepository.listAllActive();
			}
			String ward = "PROVINCE".equalsIgnoreCase(jurisdiction.scopeLevel())
					? null
					: jurisdiction.wardCode();
			for (PoliceUnitRow unit : policeUnitRepository.listActiveInScope(jurisdiction.provinceCode(), ward)) {
				merged.putIfAbsent(unit.id(), unit);
			}
		}
		return new ArrayList<>(merged.values());
	}

	private PoliceUnitSummaryResponse toResponse(PoliceUnitRow row) {
		return new PoliceUnitSummaryResponse(
				row.id(), row.code(), row.name(), row.unitType(), row.provinceCode(), row.wardCode());
	}
}
