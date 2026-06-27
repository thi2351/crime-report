package com.crime_report.modules.reportCase.service;

import com.crime_report.modules.reportCase.domain.UnitLevel;
import com.crime_report.modules.reportCase.domain.UnitType;
import com.crime_report.testsupport.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@IntegrationTest
class TransferTargetResolverIntegrationTest {

	private static final UUID CATEGORY_SOCIAL_ORDER = UUID.fromString("e0000001-0000-4000-8000-000000000001");
	private static final UUID CATEGORY_DRUGS = UUID.fromString("e0000001-0000-4000-8000-000000000002");
	private static final UUID CATEGORY_CYBER = UUID.fromString("e0000001-0000-4000-8000-000000000004");
	private static final UUID UNIT_PA05 = UUID.fromString("f0000001-0000-4000-8000-000000000006");
	private static final UUID UNIT_CID = UUID.fromString("f0000001-0000-4000-8000-000000000007");
	private static final UUID UNIT_W7948 = UUID.fromString("f0000001-0000-4000-8000-000000000001");

	@Autowired
	private TransferTargetResolver transferTargetResolver;

	@Test
	void cyberCategoryReturnsPa05InvestigationOffice() {
		var targets = transferTargetResolver.findInvestigationTargets(CATEGORY_CYBER, "12");

		assertThat(targets).hasSize(1);
		assertThat(targets.get(0).id()).isEqualTo(UNIT_PA05);
		assertThat(targets.get(0).code()).isEqualTo("UNIT-PA05");
		assertThat(targets.get(0).unitType()).isEqualTo(UnitType.INVESTIGATION_OFFICE);
		assertThat(targets.get(0).unitLevel()).isEqualTo(UnitLevel.PROVINCE);
	}

	@Test
	void drugsCategoryReturnsCidInvestigationOffice() {
		var targets = transferTargetResolver.findInvestigationTargets(CATEGORY_DRUGS, "12");

		assertThat(targets).hasSize(1);
		assertThat(targets.get(0).id()).isEqualTo(UNIT_CID);
		assertThat(targets.get(0).code()).isEqualTo("UNIT-CID-P12");
	}

	@Test
	void socialOrderCategoryReturnsEmpty() {
		assertThat(transferTargetResolver.findInvestigationTargets(CATEGORY_SOCIAL_ORDER, "12")).isEmpty();
	}

	@Test
	void excludesWardGeneralPoliceUnits() {
		var targets = transferTargetResolver.findInvestigationTargets(CATEGORY_CYBER, "12");

		assertThat(targets).extracting(u -> u.id()).doesNotContain(UNIT_W7948);
	}
}
