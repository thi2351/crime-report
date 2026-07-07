package com.crime_report.testsupport;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.datasource.init.DatabasePopulatorUtils;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;

import com.crime_report.modules.auth.docEntities.repository.RoleJpaRepository;

/**
 * H2-only: re-applies migrations/seeds H2's {@code ddl-auto: create-drop} wipes on every context
 * reload. Excluded under {@code postgres-it} (see {@link AbstractPostgresIntegrationTest}), which
 * runs against a real Postgres container where Flyway already applied these for real — running
 * this too would duplicate-insert into tables with unique constraints.
 */
@Component
@Profile("test & !postgres-it")
@Order(200)
public class TestMigrationSeedRunner implements ApplicationRunner {

	private static final String REFERENCE_SEED_SCRIPT = "db/migration/V2__reference_data.sql";
	private static final String UNIT_SHIFT_PERMISSIONS_SCRIPT = "db/migration/V19__unit_shift_permissions.sql";
	private static final String DUTY_OFFICER_CASE_LOCK_SCRIPT = "db/migration/V21__duty_officer_case_lock_permission.sql";
	private static final String URGENCY_SCORING_TEST_SCRIPT = "db/V22__urgency_scoring_test_h2.sql";
	private static final String DYNAMIC_URGENCY_TEST_SCRIPT = "db/V23__dynamic_urgency_scoring_test_h2.sql";
	private static final String DEMO_SEED_H2_SCRIPT = "db/test_demo_seed_h2.sql";

	private final DataSource dataSource;
	private final RoleJpaRepository roleRepository;

	public TestMigrationSeedRunner(DataSource dataSource, RoleJpaRepository roleRepository) {
		this.dataSource = dataSource;
		this.roleRepository = roleRepository;
	}

	@Override
	public void run(ApplicationArguments args) {
		if (roleRepository.count() > 0) {
			return;
		}
		ResourceDatabasePopulator populator = new ResourceDatabasePopulator();
		populator.addScript(new ClassPathResource(REFERENCE_SEED_SCRIPT));
		populator.addScript(new ClassPathResource(UNIT_SHIFT_PERMISSIONS_SCRIPT));
		populator.addScript(new ClassPathResource(DUTY_OFFICER_CASE_LOCK_SCRIPT));
		populator.addScript(new ClassPathResource(URGENCY_SCORING_TEST_SCRIPT));
		populator.addScript(new ClassPathResource(DYNAMIC_URGENCY_TEST_SCRIPT));
		populator.addScript(new ClassPathResource(DEMO_SEED_H2_SCRIPT));
		populator.setContinueOnError(false);
		DatabasePopulatorUtils.execute(populator, dataSource);
	}
}
