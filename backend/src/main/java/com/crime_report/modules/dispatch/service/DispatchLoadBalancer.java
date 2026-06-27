package com.crime_report.modules.dispatch.service;

import com.crime_report.modules.dispatch.domain.EligibleDutyShift;

import java.util.List;
import java.util.Random;

final class DispatchLoadBalancer {

	private DispatchLoadBalancer() {
	}

	static EligibleDutyShift pickMinimumLoad(List<EligibleDutyShift> shifts, Random random) {
		int minLoad = shifts.stream().mapToInt(EligibleDutyShift::openCaseCount).min().orElseThrow();
		List<EligibleDutyShift> tied = shifts.stream()
				.filter(shift -> shift.openCaseCount() == minLoad)
				.toList();
		return tied.get(random.nextInt(tied.size()));
	}
}
