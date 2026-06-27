package com.crime_report.modules.auth.integration;

import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;

class DemoSeedUsersIntegrationTest {

	@Test
	void demoSeedContainsExpectedUsersAndRoles() throws IOException {
		String sql = readMigrationSql() + readRegionalRosterSql() + readProvincialDutyOfficerSql();
		assertThat(sql).contains("'citizen.demo2'");
		assertThat(sql).contains("'citizen.demo3'");
		assertThat(sql).contains("'officer.demo2'");
		assertThat(sql).contains("'investigator.demo'");
		assertThat(sql).contains("'investigator.demo2'");
		assertThat(sql).contains("'commander.demo'");
		assertThat(sql).contains("'admin.demo'");
		assertThat(sql).contains("('b0000001-0000-4000-8000-000000000007', 'a0000001-0000-4000-8000-000000000006')");
		assertThat(sql).contains("'officer.banco'");
		assertThat(sql).contains("'investigator.p12.social'");
		assertThat(sql).contains("'investigator.saigon.cyber'");
		assertThat(sql).contains("'officer.p12'");
	}

	@Test
	void provincialDutyOfficerSeededAtCatp() throws IOException {
		String sql = readProvincialDutyOfficerSql();
		assertThat(sql).contains("'officer.p12'");
		assertThat(sql).contains("'WARD', '12', NULL, 'f0000001-0000-4000-8000-000000000002'");
		assertThat(sql).contains("'DUTY_OFFICER', '12', NULL");
	}

	@Test
	void regionalRosterSeedsOfficersAndInvestigatorsPerWard() throws IOException {
		String sql = readRegionalRosterSql();
		assertThat(sql).contains("'officer.saigon'");
		assertThat(sql).contains("'investigator.banco.drugs'");
		assertThat(sql).contains("'investigator.ward524.social'");
		assertThat(sql).contains("'INVESTIGATOR', '12', '2572'");
	}

	@Test
	void internalDemoUsersHaveExpectedJurisdictions() throws IOException {
		String sql = readMigrationSql();
		assertThat(sql).contains("('c0000001-0000-4000-8000-000000000002', 'b0000001-0000-4000-8000-000000000003'");
		assertThat(sql).contains("('c0000001-0000-4000-8000-000000000003', 'b0000001-0000-4000-8000-000000000004'");
		assertThat(sql).contains("('c0000001-0000-4000-8000-000000000004', 'b0000001-0000-4000-8000-000000000005'");
		assertThat(sql).contains("('c0000001-0000-4000-8000-000000000005', 'b0000001-0000-4000-8000-000000000006'");
		assertThat(sql).contains("'PROVINCE', '12', NULL, 'f0000001-0000-4000-8000-000000000002'");
	}

	private String readMigrationSql() throws IOException {
		return readClasspathSql("db/migration/V4__demo_seed.sql");
	}

	private String readRegionalRosterSql() throws IOException {
		return readClasspathSql("db/migration/V5__demo_regional_roster.sql");
	}

	private String readProvincialDutyOfficerSql() throws IOException {
		return readRegionalRosterSql();
	}

	private String readClasspathSql(String path) throws IOException {
		var resource = new ClassPathResource(path);
		try (var input = resource.getInputStream()) {
			return new String(input.readAllBytes(), StandardCharsets.UTF_8);
		}
	}
}
