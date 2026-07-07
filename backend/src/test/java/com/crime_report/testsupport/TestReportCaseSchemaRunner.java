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

/**
 * H2-only: populates the hand-maintained H2 schema mirror. Excluded under {@code postgres-it}
 * (see {@link AbstractPostgresIntegrationTest}), which runs against a real Postgres container
 * where Flyway — not this script — owns the schema.
 */
@Component
@Profile("test & !postgres-it")
@Order(100)
public class TestReportCaseSchemaRunner implements ApplicationRunner {

	private static final String SCHEMA_SCRIPT = "db/h2-report-case-schema.sql";
	private static final String DVHC_SCRIPT = "db/V10__dvhc_reference_data_h2.sql";

	private final DataSource dataSource;

	public TestReportCaseSchemaRunner(DataSource dataSource) {
		this.dataSource = dataSource;
	}

	@Override
	public void run(ApplicationArguments args) {
		ResourceDatabasePopulator populator = new ResourceDatabasePopulator();
		populator.addScript(new ClassPathResource(SCHEMA_SCRIPT));
		populator.addScript(new ClassPathResource(DVHC_SCRIPT));
		populator.setContinueOnError(false);
		DatabasePopulatorUtils.execute(populator, dataSource);
	}
}
