package com.crime_report.modules.dispatch.docentities.repository;

import org.springframework.stereotype.Repository;

import java.util.UUID;

@Repository
public class DispatchQueryRepository {

	public void findNearestAvailableUnit(UUID caseId) {
		// TODO: native query — ST_DWithin, unit_shifts join
	}
}
