package com.crime_report.modules.reportCase.unit;

import com.crime_report.shared.exception.ReportCaseErrors;
import com.crime_report.modules.auth.domain.CurrentUser;
import com.crime_report.modules.auth.domain.Jurisdiction;
import com.crime_report.modules.auth.domain.ScopeLevel;
import com.crime_report.modules.auth.service.CurrentUserService;
import com.crime_report.modules.reportCase.unit.PoliceUnitJdbcRepository;
import com.crime_report.modules.reportCase.unit.PoliceUnitRow;
import com.crime_report.modules.reportCase.lifecycle.InternalReportCaseLocationFilterPolicy;
import com.crime_report.modules.reportCase.unit.PoliceUnitSummaryResponse;
import com.crime_report.shared.exception.Errors;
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

	public List<PoliceUnitSummaryResponse> handle(String provinceCode, String wardCode) {
		CurrentUser user = currentUserService.requireCurrentUser();
		var filter = locationFilterPolicy.validateAndNormalize(user, provinceCode, wardCode);
		List<PoliceUnitRow> units = resolveUnits(user, filter.provinceCode(), filter.wardCode());
		return units.stream().map(PoliceUnitSummaryResponse::from).toList();
	}

	private List<PoliceUnitRow> resolveUnits(CurrentUser user, String provinceCode, String wardCode) {
		if (provinceCode != null) {
			return policeUnitRepository.listActiveInScope(provinceCode, wardCode);
		}
		if (user.hasScopeAll()) {
			return policeUnitRepository.listAllActive();
		}
		if (user.jurisdictions().isEmpty()) {
			throw Errors.forbidden(ReportCaseErrors.JURISDICTION_DENIED);
		}
		Map<UUID, PoliceUnitRow> merged = new LinkedHashMap<>();
		for (Jurisdiction jurisdiction : user.jurisdictions()) {
			if (ScopeLevel.is(jurisdiction.scopeLevel(), ScopeLevel.ALL)) {
				return policeUnitRepository.listAllActive();
			}
			String ward = ScopeLevel.is(jurisdiction.scopeLevel(), ScopeLevel.PROVINCE)
					? null
					: jurisdiction.wardCode();
			for (PoliceUnitRow unit : policeUnitRepository.listActiveInScope(jurisdiction.provinceCode(), ward)) {
				merged.putIfAbsent(unit.id(), unit);
			}
		}
		return new ArrayList<>(merged.values());
	}
}
