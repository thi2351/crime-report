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

	private static final String V2_SEED_SCRIPT = "db/migration/V2__seed.sql";
	private static final String V4_SEED_SCRIPT = "db/V4__seed_extended_demo_data_h2.sql";
	private static final String V5_SEED_SCRIPT = "db/V5__citizen_profile_h2.sql";
	private static final String V6_SEED_SCRIPT = "db/V6__admin_category_support_h2.sql";
	private static final String V8_SEED_SCRIPT = "db/V8__reporter_identity_decrypt_audit_h2.sql";
	private static final String V11_SEED_SCRIPT = "db/V11__evidence_upload_governance_h2.sql";
	private static final String V12_SEED_SCRIPT = "db/V12__dispatch_matrix_h2.sql";
	private static final String V14_SEED_SCRIPT = "db/V14__demo_investigator_shifts_h2.sql";
	private static final String V15_SEED_SCRIPT = "db/V15__case_routing_requests_h2.sql";
	private static final String V18_SEED_SCRIPT = "db/V18__report_case_reroute_permission_h2.sql";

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
		populator.addScript(new ClassPathResource(V2_SEED_SCRIPT));
		populator.addScript(new ClassPathResource(V4_SEED_SCRIPT));
		populator.addScript(new ClassPathResource(V5_SEED_SCRIPT));
		populator.addScript(new ClassPathResource(V6_SEED_SCRIPT));
		populator.addScript(new ClassPathResource(V8_SEED_SCRIPT));
		populator.addScript(new ClassPathResource(V11_SEED_SCRIPT));
		populator.addScript(new ClassPathResource(V12_SEED_SCRIPT));
		populator.addScript(new ClassPathResource(V14_SEED_SCRIPT));
		populator.addScript(new ClassPathResource(V15_SEED_SCRIPT));
		populator.addScript(new ClassPathResource(V18_SEED_SCRIPT));
		populator.setContinueOnError(false);
		DatabasePopulatorUtils.execute(populator, dataSource);
	}
}
