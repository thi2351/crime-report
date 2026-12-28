package com.crime_report.modules.evidence.business.command;

import com.crime_report.shared.exception.EvidenceErrors;

import com.crime_report.modules.auth.business.command.LoginCommand;
import com.crime_report.modules.auth.business.command.LoginHandler;
import com.crime_report.modules.auth.config.JwtAuthenticationConverter;
import com.crime_report.modules.evidence.domain.EvidenceUploaderType;
import com.crime_report.modules.evidence.service.EvidenceStorageService;
import com.crime_report.modules.evidence.webmodels.EvidenceFileMetadataRequest;
import com.crime_report.modules.evidence.webmodels.InitiateInternalEvidenceUploadRequest;
import com.crime_report.modules.reportCase.lifecycle.InternalCaseStatus;
import com.crime_report.shared.exception.ValidatorException;
import com.crime_report.testsupport.CaseStaffTestFixtures;
import com.crime_report.testsupport.IntegrationTest;
import com.crime_report.testsupport.TestSecurityContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

@IntegrationTest
@TestPropertySource(properties =
		"spring.datasource.url=jdbc:h2:mem:report_case_test_evidence_internal;MODE=PostgreSQL;DB_CLOSE_DELAY=-1")
class InitiateInternalEvidenceUploadIntegrationTest {

	private static final UUID OFFICER_DEMO_ID = UUID.fromString("b0000001-0000-4000-8000-000000000002");
	private static final UUID CATEGORY_ID = UUID.fromString("e0000001-0000-4000-8000-000000000001");
	private static final UUID WARD_UNIT_ID = UUID.fromString("f0000001-0000-4000-8000-000000000001");

	@MockitoBean
	EvidenceStorageService storageService;

	@Autowired
	private LoginHandler loginHandler;

	@Autowired
	private InitiateInternalEvidenceUploadHandler initiateHandler;

	@Autowired
	private JwtDecoder jwtDecoder;

	@Autowired
	private JwtAuthenticationConverter jwtAuthenticationConverter;

	@Autowired
	private JdbcTemplate jdbc;

	@BeforeEach
	void setUpStorageMocks() {
		when(storageService.buildStorageKey(any(), any(), anyString()))
				.thenAnswer(inv -> "cases/" + inv.getArgument(0) + "/" + inv.getArgument(1) + "_" + inv.getArgument(2));
		when(storageService.bucket()).thenReturn("evidence");
		when(storageService.createPresignedPutUrl(anyString(), anyString(), anyInt()))
				.thenAnswer(inv -> "https://storage.test/internal/" + inv.getArgument(0));
	}

	@Test
	void initiateInternalUpload_returnsInternalUploadUrl() {
		authenticateOfficer();
		UUID caseId = insertAssignedCase("RC-INT-INIT-001", InternalCaseStatus.VERIFYING);

		var response = initiateHandler.handle(caseId, new InitiateInternalEvidenceUploadRequest(
				false,
				new EvidenceFileMetadataRequest[] {
						new EvidenceFileMetadataRequest("report.pdf", "application/pdf", 4096),
				}));

		assertThat(response.uploadUrls()).hasSize(1);
		assertThat(response.uploadUrls().get(0).uploadUrl()).contains("/internal/");

		String uploaderType = jdbc.queryForObject(
				"SELECT uploader_type FROM evidence_files WHERE case_id = ?",
				String.class,
				caseId);
		assertThat(uploaderType).isEqualTo(EvidenceUploaderType.INTERNAL.name());
	}

	@Test
	void initiateInternalUpload_succeedsInInvestigationPhase() {
		authenticateOfficer();
		UUID caseId = insertAssignedCase("RC-INT-INIT-INV", InternalCaseStatus.TRANSFERRED_TO_INVESTIGATION);

		var response = initiateHandler.handle(caseId, new InitiateInternalEvidenceUploadRequest(
				false,
				new EvidenceFileMetadataRequest[] {
						new EvidenceFileMetadataRequest("scene.jpg", "image/jpeg", 2048),
				}));

		assertThat(response.uploadUrls()).hasSize(1);
	}

	@Test
	void initiateInternalUpload_rejectsNewStatus() {
		authenticateOfficer();
		UUID caseId = insertAssignedCase("RC-INT-INIT-NEW", InternalCaseStatus.NEW);

		assertThatThrownBy(() -> initiateHandler.handle(caseId, new InitiateInternalEvidenceUploadRequest(
				false,
				new EvidenceFileMetadataRequest[] {
						new EvidenceFileMetadataRequest("report.pdf", "application/pdf", 4096),
				})))
				.isInstanceOf(ValidatorException.class)
				.satisfies(ex -> assertThat(((ValidatorException) ex).getErrors())
						.contains(EvidenceErrors.CASE_NOT_IN_EVIDENCE_UPLOAD_PHASE));
	}

	@Test
	void initiateInternalUpload_rejectsClosedCase() {
		authenticateOfficer();
		UUID caseId = insertAssignedCase("RC-INT-INIT-CLOSED", InternalCaseStatus.RESOLVED);

		assertThatThrownBy(() -> initiateHandler.handle(caseId, new InitiateInternalEvidenceUploadRequest(
				false,
				new EvidenceFileMetadataRequest[] {
						new EvidenceFileMetadataRequest("report.pdf", "application/pdf", 4096),
				})))
				.isInstanceOf(ValidatorException.class)
				.satisfies(ex -> assertThat(((ValidatorException) ex).getErrors())
						.contains(EvidenceErrors.CASE_CLOSED_FOR_EVIDENCE));
	}

	private void authenticateOfficer() {
		var login = loginHandler.handle(new LoginCommand("officer.demo", "Password123!"));
		TestSecurityContext.setJwt(jwtDecoder.decode(login.accessToken()), jwtAuthenticationConverter);
	}

	private UUID insertAssignedCase(String caseCode, InternalCaseStatus status) {
		UUID caseId = UUID.randomUUID();
		Instant now = Instant.now();
		jdbc.update(
				"""
				INSERT INTO report_cases (
				    id, case_code, category_id, description, occurred_at, reported_at, status,
				    has_weapon, is_happening_now, has_injured_people,
				    urgency_score, urgency_level, urgency_status,
				    province_code, ward_code, address_text,
				    handling_unit_id, receiving_unit_id, version, created_at, updated_at
				) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
				""",
				caseId,
				caseCode,
				CATEGORY_ID,
				"Internal evidence initiate test",
				Timestamp.from(now),
				Timestamp.from(now),
				status.name(),
				false,
				false,
				false,
				50,
				"MEDIUM",
				"Preliminary",
				"12",
				"7948",
				"123 Demo Street",
				WARD_UNIT_ID,
				WARD_UNIT_ID,
				1,
				Timestamp.from(now),
				Timestamp.from(now));
		CaseStaffTestFixtures.seedPrimaryStaff(jdbc, caseId, OFFICER_DEMO_ID);
		return caseId;
	}
}
