package com.crime_report.modules.reportCase.lifecycle;

import com.crime_report.testsupport.AbstractPostgresIntegrationTest;

import com.crime_report.testsupport.CitizenTestFixtures;
import com.crime_report.modules.auth.business.command.RegisterCitizenHandler;
import com.crime_report.modules.auth.config.JwtAuthenticationConverter;
import com.crime_report.modules.evidence.docentities.EvidenceFileEntity;
import com.crime_report.modules.evidence.docentities.repository.EvidenceFileJpaRepository;
import com.crime_report.modules.evidence.domain.EvidenceUploadStatus;
import com.crime_report.modules.reportCase.activity.CaseActivityRecorder;
import com.crime_report.testsupport.CaseActivityTestSupport;
import com.crime_report.modules.reportCase.lifecycle.CitizenCaseLinkJdbcRepository;
import com.crime_report.modules.reportCase.lifecycle.InternalCaseStatus;
import com.crime_report.modules.reportCase.lifecycle.PublicCaseStatus;
import com.crime_report.shared.exception.ValidatorException;
import com.crime_report.testsupport.TestSecurityContext;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jwt.JwtDecoder;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

public class CitizenReportCaseDetailIntegrationTest extends AbstractPostgresIntegrationTest {

	private static final UUID CATEGORY_ID = UUID.fromString("e0000001-0000-4000-8000-000000000001");

	private static final String INSERT_REPORT_CASE =
			"INSERT INTO report_cases (id, case_code, category_id, description, occurred_at, reported_at, status, urgency_score, urgency_level, urgency_status, province_code, ward_code, address_text, incident_location, version, created_at, updated_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ST_SetSRID(ST_MakePoint(106.7, 10.8), 4326)::geography, ?, ?, ?)";

	@Autowired
	private RegisterCitizenHandler registerHandler;

	@Autowired
	private GetCitizenReportCaseDetailQueryHandler detailHandler;

	@Autowired
	private JwtDecoder jwtDecoder;

	@Autowired
	private JwtAuthenticationConverter jwtAuthenticationConverter;

	@Autowired
	private JdbcTemplate jdbc;

	@Autowired
	private CitizenCaseLinkJdbcRepository citizenCaseLinkRepository;

	@Autowired
	private CaseActivityRecorder activityRecorder;

	@Autowired
	private EvidenceFileJpaRepository evidenceRepository;

	@Test
	void citizenViewsOwnedCaseDetail() {
		var registered = registerHandler.handle(CitizenTestFixtures.registerCommand(
				"cm03.owner", "cm03.owner@demo.local"));
		String lookupKey = "stub-subject:" + userIdFromAccessToken(registered.accessToken());
		TestSecurityContext.setJwt(jwtDecoder.decode(registered.accessToken()), jwtAuthenticationConverter);

		UUID caseId = UUID.randomUUID();
		Instant reportedAt = Instant.parse("2026-03-01T10:00:00Z");
		Instant reviewAt = Instant.parse("2026-03-02T11:00:00Z");
		insertReportCase(caseId, "RC-CM03-001", InternalCaseStatus.VERIFYING, reportedAt);

		citizenCaseLinkRepository.insert(lookupKey, caseId, reportedAt);
		CaseActivityTestSupport.seedPublicTimeline(
				activityRecorder, caseId, userIdFromAccessToken(registered.accessToken()), reportedAt, reviewAt);

		Instant expiresAt = Instant.now().plusSeconds(7200);
		evidenceRepository.save(pendingEvidence(caseId, "photo.jpg", expiresAt));
		evidenceRepository.save(uploadedEvidence(caseId, "clip.mp4"));

		var detail = detailHandler.handle("RC-CM03-001");

		assertThat(detail.caseCode()).isEqualTo("RC-CM03-001");
		assertThat(detail.publicStatus()).isEqualTo(PublicCaseStatus.UNDER_REVIEW);
		assertThat(detail.location().addressText()).isEqualTo("123 Demo Street");
		assertThat(detail.timeline()).hasSize(2);
		assertThat(detail.timeline().get(0).publicStatus()).isEqualTo(PublicCaseStatus.RECEIVED);
		assertThat(detail.timeline().get(1).publicStatus()).isEqualTo(PublicCaseStatus.UNDER_REVIEW);
		assertThat(detail.evidenceSummary().totalFiles()).isEqualTo(2);
		assertThat(detail.evidenceSummary().pendingUpload()).isEqualTo(1);
		assertThat(detail.evidenceSummary().uploaded()).isEqualTo(1);
		assertThat(detail.evidence()).hasSize(2);
		assertThat(detail.evidence().get(0).uploadExpiresAt()).isNotNull();
		assertThat(detail.evidence().get(0).uploadExpiresAt()).isAfter(Instant.now());
	}

	@Test
	void detailWithoutAuthenticationThrows() {
		// SecurityContextClearExtension clears context after each test —
		// no JWT set means no authentication principal
		assertThatThrownBy(() -> detailHandler.handle("NONEXISTENT-CODE"))
				.isInstanceOf(ValidatorException.class)
				.satisfies(ex -> assertThat(((ValidatorException) ex).getHttpCode()).isEqualTo(HttpStatus.UNAUTHORIZED));
	}

	@Test
	void nonOwnerGetsNotFound() {
		var owner = registerHandler.handle(CitizenTestFixtures.registerCommand(
				"cm03.owner2", "cm03.owner2@demo.local"));
		var other = registerHandler.handle(CitizenTestFixtures.registerCommand(
				"cm03.other", "cm03.other@demo.local"));

		UUID caseId = UUID.randomUUID();
		Instant now = Instant.now();
		insertReportCase(caseId, "RC-CM03-002", InternalCaseStatus.NEW, now);
		String ownerLookupKey = "stub-subject:" + userIdFromAccessToken(owner.accessToken());
		citizenCaseLinkRepository.insert(ownerLookupKey, caseId, now);

		TestSecurityContext.setJwt(jwtDecoder.decode(other.accessToken()), jwtAuthenticationConverter);

		assertThatThrownBy(() -> detailHandler.handle("RC-CM03-002"))
				.isInstanceOf(ValidatorException.class)
				.satisfies(e -> assertThat(((ValidatorException) e).getHttpCode().value()).isEqualTo(404));
	}

	private UUID userIdFromAccessToken(String accessToken) {
		return UUID.fromString(jwtDecoder.decode(accessToken).getSubject());
	}

	private void insertReportCase(UUID caseId, String caseCode, InternalCaseStatus status, Instant reportedAt) {
		jdbc.update(
				INSERT_REPORT_CASE,
				caseId,
				caseCode,
				CATEGORY_ID,
				"Demo report description",
				Timestamp.from(reportedAt.minusSeconds(3600)),
				Timestamp.from(reportedAt),
				status.name(),
				50,
				"MEDIUM",
				"Preliminary",
			"12",
			"7948",
			"123 Demo Street",
				1,
				Timestamp.from(reportedAt),
				Timestamp.from(reportedAt));
	}

	private static EvidenceFileEntity pendingEvidence(UUID caseId, String fileName, Instant expiresAt) {
		Instant now = Instant.now();
		UUID evidenceId = UUID.randomUUID();
		var entity = new EvidenceFileEntity();
		entity.setId(evidenceId);
		entity.setFriendlyEvidenceId(fileName);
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
		entity.setFriendlyEvidenceId(fileName);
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
