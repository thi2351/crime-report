package com.crime_report.testsupport;

import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

/**
 * Runs against a real PostGIS/Postgres container with Flyway migrations actually applied and
 * {@code ddl-auto: validate} enabled — unlike {@link IntegrationTest}'s H2 schema, which mirrors
 * columns by hand and never runs a migration. H2 kept province_code/ward_code as VARCHAR the whole
 * time, so it could never have caught the V28/V29 saga (INTEGER-vs-String operator errors, then
 * Hibernate schema-validate failing on {@code OfficerJurisdictionEntity}): those only reproduce
 * against the real engine with real migrations. Use this base for anything touching schema shape,
 * FK constraints, or raw SQL type coercion; use {@link IntegrationTest} (fast, in-memory) otherwise.
 */
@SpringBootTest(properties = {
		"spring.flyway.enabled=true",
		"spring.jpa.hibernate.ddl-auto=validate"
})
@ActiveProfiles({"test", "postgres-it"})
@Testcontainers(disabledWithoutDocker = true)
@ExtendWith(SecurityContextClearExtension.class)
public abstract class AbstractPostgresIntegrationTest {

	@Container
	static final PostgreSQLContainer<?> POSTGRES =
			new PostgreSQLContainer<>(DockerImageName.parse("postgis/postgis:16-3.4").asCompatibleSubstituteFor("postgres"))
					.withDatabaseName("report_case_test")
					.withUsername("app")
					.withPassword("app");

	@DynamicPropertySource
	static void registerPostgres(DynamicPropertyRegistry registry) {
		registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
		registry.add("spring.datasource.username", POSTGRES::getUsername);
		registry.add("spring.datasource.password", POSTGRES::getPassword);
	}
}
