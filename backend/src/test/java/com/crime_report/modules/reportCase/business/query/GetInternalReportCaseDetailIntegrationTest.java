package com.crime_report.modules.reportCase.business.query;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jwt.JwtDecoder;

import com.crime_report.modules.auth.business.command.LoginCommand;
import com.crime_report.modules.auth.business.command.LoginHandler;
import com.crime_report.modules.auth.config.JwtAuthenticationConverter;
import com.crime_report.modules.evidence.docEntities.EvidenceFileEntity;
import com.crime_report.modules.evidence.docEntities.repository.EvidenceFileJpaRepository;
import com.crime_report.modules.evidence.domain.EvidenceUploadStatus;
import com.crime_report.modules.reportCase.domain.InternalCaseStatus;
import com.crime_report.modules.reportCase.service.CaseActivityRecorder;
import com.crime_report.testsupport.CaseActivityTestSupport;
import com.crime_report.shared.exception.ValidatorException;
import com.crime_report.testsupport.IntegrationTest;
import com.crime_report.testsupport.TestSecurityContext;

@IntegrationTest
class GetInternalReportCaseDetailIntegrationTest {

	private static final UUID CATEGORY_ID = UUID.fromString("e0000001-0000-4000-8000-000000000001");
	private static final UUID OFFICER_DEMO_ID = UUID.fromString("b0000001-0000-4000-8000-000000000002");
	private static final UUID WARD_UNIT_ID = UUID.fromString("f0000001-0000-4000-8000-000000000001");

	@Autowired
	private LoginHandler loginHandler;

	@Autowired
	private GetInternalReportCaseDetailQueryHandler detailHandler;

	@Autowired
	private JwtDecoder jwtDecoder;

	@Autowired
	private JwtAuthenticationConverter jwtAuthenticationConverter;

	@Autowired
	private JdbcTemplate jdbc;

	@Autowired
	private CaseActivityRecorder activityRecorder;

	@Autowired
	private EvidenceFileJpaRepository evidenceRepository;

	@Test
	void officerViewsInScopeCaseDetailWithHistoryEvidenceAndAssignment() {
		authenticateOfficer();

		UUID caseId = UUID.randomUUID();
		UUID assignedUnitId = WARD_UNIT_ID;
		Instant reportedAt = Instant.parse("2026-04-01T10:00:00Z");
		Instant reviewAt = Instant.parse("2026-04-02T11:00:00Z");

		insertReportCase(
				caseId, "RC-CM06-001", "12", "7948", InternalCaseStatus.VERIFYING,
				assignedUnitId, OFFICER_DEMO_ID, reportedAt);
		CaseActivityTestSupport.seedSubmitted(activityRecorder, caseId, reportedAt);
		CaseActivityTestSupport.seedStatusChanged(
				activityRecorder,
				caseId,
				OFFICER_DEMO_ID,
				"officer.demo",
				InternalCaseStatus.NEW,
				InternalCaseStatus.VERIFYING,
				"Start verification",
				reviewAt);

		Instant expiresAt = Instant.now().plusSeconds(7200);
		evidenceRepository.save(pendingEvidence(caseId, "photo.jpg", expiresAt));
		evidenceRepository.save(uploadedEvidence(caseId, "clip.mp4"));

		var detail = detailHandler.handle(caseId);

		assertThat(detail.caseCode()).isEqualTo("RC-CM06-001");
		assertThat(detail.status()).isEqualTo(InternalCaseStatus.VERIFYING.name());
		assertThat(detail.categoryCode()).isEqualTo("SOCIAL_ORDER");
		assertThat(detail.urgencyLevel()).isEqualTo("MEDIUM");
		assertThat(detail.location().wardCode()).isEqualTo("7948");
		assertThat(detail.handlingUnitId()).isEqualTo(assignedUnitId);
		assertThat(detail.primaryOfficerId()).isEqualTo(OFFICER_DEMO_ID);
		assertThat(detail.primaryOfficerUsername()).isEqualTo("officer.demo");
		assertThat(detail.handlingUnitName()).isEqualTo("CAP Phường Bến Thành");
		assertThat(detail.receivingUnitId()).isEqualTo(assignedUnitId);
		assertThat(detail.version()).isEqualTo(1);
		assertThat(detail.activityLog()).hasSize(2);
		assertThat(detail.activityLog().get(1).details()).anySatisfy(item -> {
			assertThat(item.label()).isEqualTo("Sang");
			assertThat(item.value()).isEqualTo("Đang xác minh");
		});
		assertThat(detail.activityLog().get(1).actorName()).isEqualTo("officer.demo");
		assertThat(detail.evidenceSummary().totalFiles()).isEqualTo(2);
		assertThat(detail.evidence()).hasSize(2);
		assertThat(detail.evidence().get(0).uploadExpiresAt()).isAfter(Instant.now());
	}

	@Test
	void outOfJurisdictionReturnsNotFound() {
		authenticateOfficer();

		UUID caseId = UUID.randomUUID();
		Instant now = Instant.parse("2026-04-01T10:00:00Z");
		insertReportCase(caseId, "RC-CM06-OUT", "11", "267", InternalCaseStatus.NEW, null, null, now);

		assertThatThrownBy(() -> detailHandler.handle(caseId))
				.isInstanceOf(ValidatorException.class)
				.satisfies(ex -> assertThat(((ValidatorException) ex).getHttpCode().value())
						.isEqualTo(HttpStatus.NOT_FOUND.value()));
	}

	@Test
	void missingCaseReturnsNotFound() {
		authenticateOfficer();

		assertThatThrownBy(() -> detailHandler.handle(UUID.randomUUID()))
				.isInstanceOf(ValidatorException.class)
				.satisfies(ex -> assertThat(((ValidatorException) ex).getHttpCode().value())
						.isEqualTo(HttpStatus.NOT_FOUND.value()));
	}

	@Test
	void provinceCommanderViewsInScopeCaseDetailWithoutAutoTransition() {
		authenticate("commander.province.demo");

		UUID caseId = UUID.randomUUID();
		Instant now = Instant.parse("2026-04-01T10:00:00Z");
		insertReportCase(caseId, "RC-PROV-IN", "12", "2572", InternalCaseStatus.NEW, null, null, now);

		var detail = detailHandler.handle(caseId);

		assertThat(detail.caseCode()).isEqualTo("RC-PROV-IN");
		assertThat(detail.location().wardCode()).isEqualTo("2572");
		assertThat(detail.status()).isEqualTo(InternalCaseStatus.NEW.name());
	}

	@Test
	void assignedOfficerOpeningNewCaseBeginsVerification() {
		authenticateOfficer();

		UUID caseId = UUID.randomUUID();
		Instant reportedAt = Instant.parse("2026-04-01T10:00:00Z");
		insertReportCase(
				caseId, "RC-OPEN-NEW", "12", "7948", InternalCaseStatus.NEW,
				WARD_UNIT_ID, OFFICER_DEMO_ID, reportedAt);

		var detail = detailHandler.handle(caseId);

		assertThat(detail.status()).isEqualTo(InternalCaseStatus.VERIFYING.name());
		assertThat(detail.version()).isEqualTo(2);
		assertThat(detail.activityLog()).anySatisfy(entry -> {
			assertThat(entry.eventType()).isEqualTo("CASE_OPENED");
			assertThat(entry.details()).anySatisfy(item ->
					assertThat(item.value()).isEqualTo("Đang xác minh"));
		});

		String dbStatus = jdbc.queryForObject(
				"SELECT status FROM report_cases WHERE id = ?", String.class, caseId);
		assertThat(dbStatus).isEqualTo(InternalCaseStatus.VERIFYING.name());
	}

	@Test
	void secondDetailFetchAfterVerificationIsIdempotent() {
		authenticateOfficer();

		UUID caseId = UUID.randomUUID();
		Instant reportedAt = Instant.parse("2026-04-01T10:00:00Z");
		insertReportCase(
				caseId, "RC-OPEN-IDEM", "12", "7948", InternalCaseStatus.NEW,
				WARD_UNIT_ID, OFFICER_DEMO_ID, reportedAt);

		detailHandler.handle(caseId);
		var second = detailHandler.handle(caseId);

		assertThat(second.status()).isEqualTo(InternalCaseStatus.VERIFYING.name());
		assertThat(second.version()).isEqualTo(2);
		Long eventCount = jdbc.queryForObject(
				"SELECT COUNT(*) FROM case_events WHERE case_id = ? AND event_type = ?",
				Long.class,
				caseId,
				"STATUS_CHANGED");
		assertThat(eventCount).isGreaterThanOrEqualTo(1L);
	}

	@Test
	void provinceCommanderOutOfProvinceReturnsNotFound() {
		authenticate("commander.province.demo");

		UUID caseId = UUID.randomUUID();
		Instant now = Instant.parse("2026-04-01T10:00:00Z");
		insertReportCase(caseId, "RC-PROV-OUT", "11", "267", InternalCaseStatus.NEW, null, null, now);

		assertThatThrownBy(() -> detailHandler.handle(caseId))
				.isInstanceOf(ValidatorException.class)
				.satisfies(ex -> assertThat(((ValidatorException) ex).getHttpCode().value())
						.isEqualTo(HttpStatus.NOT_FOUND.value()));
	}

	private void authenticateOfficer() {
		authenticate("officer.demo");
	}

	private void authenticate(String username) {
		var login = loginHandler.handle(new LoginCommand(username, "Password123!"));
		TestSecurityContext.setJwt(jwtDecoder.decode(login.accessToken()), jwtAuthenticationConverter);
	}

	private void insertReportCase(
			UUID caseId,
			String caseCode,
			String provinceCode,
			String wardCode,
			InternalCaseStatus status,
			UUID assignedUnitId,
			UUID assignedOfficerId,
			Instant reportedAt) {
		jdbc.update(
				"""
				INSERT INTO report_cases (
				    id, case_code, category_id, description, occurred_at, reported_at, status,
				    has_weapon, is_happening_now, has_injured_people,
				    urgency_score, urgency_level, urgency_status,
				    province_code, ward_code, address_text,
				    handling_unit_id, primary_officer_id, receiving_unit_id, version, created_at, updated_at
				) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
				""",
				caseId,
				caseCode,
				CATEGORY_ID,
				"Internal detail test case",
				Timestamp.from(reportedAt),
				Timestamp.from(reportedAt),
				status.name(),
				false,
				false,
				false,
				50,
				"MEDIUM",
				"Preliminary",
				provinceCode,
				wardCode,
				"Test address",
				assignedUnitId,
				assignedOfficerId,
				assignedUnitId,
				1,
				Timestamp.from(reportedAt),
				Timestamp.from(reportedAt));
	}

	private static EvidenceFileEntity pendingEvidence(UUID caseId, String fileName, Instant expiresAt) {
		Instant now = Instant.now();
		UUID evidenceId = UUID.randomUUID();
		var entity = new EvidenceFileEntity();
		entity.setId(evidenceId);
		entity.setFriendlyEvidenceId(evidenceId.toString());
		entity.setCaseId(caseId);
		entity.setFileName(fileName);
		entity.setFileType("image");
		entity.setMimeType("image/jpeg");
		entity.setFileSize(2048);
		entity.setStorageBucket("evidence");
		entity.setStorageKey("cases/" + caseId + "/" + evidenceId + "_" + fileName);
		entity.setUploadStatus(EvidenceUploadStatus.PendingUpload);
		entity.setUploadExpiresAt(expiresAt);
		entity.setCreatedAt(now);
		entity.setUpdatedAt(now);
		return entity;
	}

	private static EvidenceFileEntity uploadedEvidence(UUID caseId, String fileName) {
		Instant now = Instant.now();
		UUID evidenceId = UUID.randomUUID();
		var entity = new EvidenceFileEntity();
		entity.setId(evidenceId);
		entity.setFriendlyEvidenceId(evidenceId.toString());
		entity.setCaseId(caseId);
		entity.setFileName(fileName);
		entity.setFileType("video");
		entity.setMimeType("video/mp4");
		entity.setFileSize(4096);
		entity.setStorageBucket("evidence");
		entity.setStorageKey("cases/" + caseId + "/" + evidenceId + "_" + fileName);
		entity.setUploadStatus(EvidenceUploadStatus.Uploaded);
		entity.setUploadedAt(now);
		entity.setCreatedAt(now);
		entity.setUpdatedAt(now);
		return entity;
	}
}
