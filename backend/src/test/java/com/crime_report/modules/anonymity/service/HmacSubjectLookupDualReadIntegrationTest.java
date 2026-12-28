package com.crime_report.modules.anonymity.service;

import com.crime_report.shared.pagination.PageRequest;
import com.crime_report.shared.pagination.SortDirection;
import com.crime_report.modules.auth.business.command.RegisterCitizenHandler;
import com.crime_report.modules.auth.config.JwtAuthenticationConverter;
import com.crime_report.modules.reportCase.lifecycle.GetCitizenReportCasesQuery;
import com.crime_report.modules.reportCase.lifecycle.GetCitizenReportCasesQueryHandler;
import com.crime_report.modules.auth.service.JwtTokenService;
import com.crime_report.testsupport.CitizenTestFixtures;
import com.crime_report.testsupport.SecurityContextClearExtension;
import com.crime_report.testsupport.TestSecurityContext;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
@ExtendWith(SecurityContextClearExtension.class)
@TestPropertySource(properties = {
		"app.anonymity.dek=WdQx2JytnIEFvRAkeCgIr1GwYiVqiI4BCukliA+LyvM=",
		"app.anonymity.key-id=dek-v1",
		"app.anonymity.subject-lookup-pepper=test-hmac-pepper-value",
		"spring.datasource.url=jdbc:h2:mem:report_case_test_hmac_dual;MODE=PostgreSQL;DB_CLOSE_DELAY=-1"
})
class HmacSubjectLookupDualReadIntegrationTest {

	private static final UUID CATEGORY_ID = UUID.fromString("e0000001-0000-4000-8000-000000000001");

	@Autowired
	private RegisterCitizenHandler registerHandler;

	@Autowired
	private GetCitizenReportCasesQueryHandler listHandler;

	@Autowired
	private SubjectLookupKeyDeriver subjectLookupKeyDeriver;

	@Autowired
	private JdbcTemplate jdbc;

	@Autowired
	private JwtTokenService jwtTokenService;

	@Autowired
	private JwtDecoder jwtDecoder;

	@Autowired
	private JwtAuthenticationConverter jwtAuthenticationConverter;

	@Test
	void listsCasesLinkedWithLegacyStubKeyWhenHmacDeriverActive() {
		var registered = registerHandler.handle(CitizenTestFixtures.registerCommand(
				"dual-read-citizen", "dual-read-citizen@test.local"));
		UUID userId = jwtTokenService.fromJwt(jwtDecoder.decode(registered.accessToken())).id();
		TestSecurityContext.setJwt(jwtDecoder.decode(registered.accessToken()), jwtAuthenticationConverter);

		UUID caseId = UUID.randomUUID();
		Instant now = Instant.parse("2026-06-01T10:00:00Z");
		jdbc.update(
				"""
				INSERT INTO report_cases (id, case_code, category_id, description, occurred_at,
				    reported_at, status, has_weapon, is_happening_now, has_injured_people,
				    urgency_score, urgency_level, urgency_status, province_code, ward_code,
				    address_text, version, created_at, updated_at)
				VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
				""",
				caseId,
				"RC-DUAL-LEGACY",
				CATEGORY_ID,
				"legacy link case",
				Timestamp.from(now),
				Timestamp.from(now),
				"NEW",
				false,
				false,
				false,
				1,
				"MEDIUM",
				"Preliminary",
				"12",
				"7948",
				"addr",
				1,
				Timestamp.from(now),
				Timestamp.from(now));
		jdbc.update(
				"""
				INSERT INTO citizen_case_links (id, subject_lookup_key, case_id, created_at)
				VALUES (?, ?, ?, ?)
				""",
				UUID.randomUUID(),
				StubSubjectLookupKeyDeriver.legacyKey(userId),
				caseId,
				Timestamp.from(now));

		var page = listHandler.handle(new GetCitizenReportCasesQuery(
				com.crime_report.shared.pagination.PageRequest.of(0, 20),
				com.crime_report.shared.pagination.SortDirection.DESC,
				null));

		assertThat(page.content()).extracting(c -> c.caseCode()).contains("RC-DUAL-LEGACY");
		assertThat(subjectLookupKeyDeriver).isInstanceOf(HmacSubjectLookupKeyDeriver.class);
		assertThat(subjectLookupKeyDeriver.compute(userId))
				.isNotEqualTo(StubSubjectLookupKeyDeriver.legacyKey(userId));
	}
}
