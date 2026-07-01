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

@Component
@Profile("test")
@Order(200)
public class TestMigrationSeedRunner implements ApplicationRunner {

	private static final String REFERENCE_SEED_SCRIPT = "db/migration/V2__reference_data.sql";
	private static final String UNIT_SHIFT_PERMISSIONS_SCRIPT = "db/migration/V19__unit_shift_permissions.sql";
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
		populator.addScript(new ClassPathResource(DEMO_SEED_H2_SCRIPT));
		populator.setContinueOnError(false);
		DatabasePopulatorUtils.execute(populator, dataSource);
	}
}
