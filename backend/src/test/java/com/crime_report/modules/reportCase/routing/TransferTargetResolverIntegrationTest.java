package com.crime_report.modules.reportCase.routing;

import com.crime_report.testsupport.AbstractPostgresIntegrationTest;

import com.crime_report.modules.reportCase.routing.InvestigationTargetScope;
import com.crime_report.modules.reportCase.unit.UnitLevel;
import com.crime_report.modules.reportCase.unit.UnitType;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class TransferTargetResolverIntegrationTest extends AbstractPostgresIntegrationTest {

	private static final UUID CATEGORY_SOCIAL_ORDER = UUID.fromString("e0000001-0000-4000-8000-000000000001");
	private static final UUID CATEGORY_DRUGS = UUID.fromString("e0000001-0000-4000-8000-000000000002");
	private static final UUID CATEGORY_CYBER = UUID.fromString("e0000001-0000-4000-8000-000000000004");
	private static final UUID UNIT_PA05 = UUID.fromString("f0000001-0000-4000-8000-000000000006");
	private static final UUID UNIT_CID = UUID.fromString("f0000001-0000-4000-8000-000000000007");
	private static final UUID UNIT_INV_W7948 = UUID.fromString("f0000001-0000-4000-8000-000000000008");
	private static final UUID UNIT_W7948 = UUID.fromString("f0000001-0000-4000-8000-000000000001");

	@Autowired
	private TransferTargetResolver transferTargetResolver;

	@Test
	void cyberCategoryReturnsWardGeneralAndPa05() {
		var targets = transferTargetResolver.findInvestigationTargetsWithScope(CATEGORY_CYBER, "12", "7948");

		assertThat(targets).hasSize(2);
		assertThat(targets.get(0).unit().id()).isEqualTo(UNIT_INV_W7948);
		assertThat(targets.get(0).scope()).isEqualTo(InvestigationTargetScope.WARD_GENERAL);
		assertThat(targets.get(1).unit().id()).isEqualTo(UNIT_PA05);
		assertThat(targets.get(1).scope()).isEqualTo(InvestigationTargetScope.PROVINCE_SPECIALIZED);
		assertThat(targets.get(1).unit().unitType()).isEqualTo(UnitType.INVESTIGATION_OFFICE);
		assertThat(targets.get(1).unit().unitLevel()).isEqualTo(UnitLevel.PROVINCE);
	}

	@Test
	void drugsCategoryReturnsWardGeneralAndCid() {
		var targets = transferTargetResolver.findInvestigationTargetsWithScope(CATEGORY_DRUGS, "12", "7948");

		assertThat(targets).hasSize(2);
		assertThat(targets.get(0).unit().id()).isEqualTo(UNIT_INV_W7948);
		assertThat(targets.get(1).unit().id()).isEqualTo(UNIT_CID);
	}

	@Test
	void socialOrderCategoryReturnsWardGeneralOnly() {
		var targets = transferTargetResolver.findInvestigationTargetsWithScope(CATEGORY_SOCIAL_ORDER, "12", "7948");

		assertThat(targets).hasSize(1);
		assertThat(targets.get(0).unit().id()).isEqualTo(UNIT_INV_W7948);
		assertThat(targets.get(0).scope()).isEqualTo(InvestigationTargetScope.WARD_GENERAL);
	}

	@Test
	void socialOrderWithoutWardCodeReturnsEmpty() {
		assertThat(transferTargetResolver.findInvestigationTargets(CATEGORY_SOCIAL_ORDER, "12")).isEmpty();
	}

	@Test
	void excludesWardGeneralPoliceUnits() {
		var targets = transferTargetResolver.findInvestigationTargetsWithScope(CATEGORY_CYBER, "12", "7948");

		assertThat(targets).extracting(t -> t.unit().id()).doesNotContain(UNIT_W7948);
	}
}
