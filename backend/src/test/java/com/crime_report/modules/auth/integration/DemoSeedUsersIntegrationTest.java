package com.crime_report.modules.auth.integration;

import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;

class DemoSeedUsersIntegrationTest {

	@Test
	void demoSeedContainsExpectedUsersAndRoles() throws IOException {
		String sql = readMigrationSql();
		assertThat(sql).contains("'citizen.demo2'");
		assertThat(sql).contains("'citizen.demo3'");
		assertThat(sql).contains("'officer.demo2'");
		assertThat(sql).contains("'investigator.demo'");
		assertThat(sql).contains("'investigator.demo2'");
		assertThat(sql).contains("'commander.demo'");
		assertThat(sql).contains("'admin.demo'");
		assertThat(sql).contains("('b0000001-0000-4000-8000-000000000007', 'a0000001-0000-4000-8000-000000000006')");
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
		var resource = new ClassPathResource("db/migration/V4__seed_extended_demo_data.sql");
		try (var input = resource.getInputStream()) {
			return new String(input.readAllBytes(), StandardCharsets.UTF_8);
		}
	}
}
