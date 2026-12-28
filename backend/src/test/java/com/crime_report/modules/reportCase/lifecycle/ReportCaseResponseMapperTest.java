package com.crime_report.modules.reportCase.lifecycle;

import com.crime_report.modules.evidence.docentities.EvidenceFileEntity;
import com.crime_report.modules.evidence.domain.EvidenceUploadStatus;
import com.crime_report.modules.reportCase.lifecycle.InternalCaseStatus;
import com.crime_report.modules.reportCase.lifecycle.ReportCaseWithCategoryRow;
import com.crime_report.modules.reportCase.activity.CaseEventView;
import com.crime_report.modules.reportCase.lifecycle.PublicCaseStatus;
import com.crime_report.modules.reportCase.lifecycle.ReportCaseRow;
import com.crime_report.modules.reportCase.lifecycle.EvidenceSummaryResponse;
import com.crime_report.modules.reportCase.activity.PublicTimelineEntry;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class ReportCaseResponseMapperTest {

	private final ReportCaseResponseMapper mapper = new ReportCaseResponseMapper();

	@Test
	void citizenDetailMapsPublicFieldsAndFiltersDeletedEvidence() {
		Instant now = Instant.parse("2026-01-15T10:00:00Z");
		Instant expiresAt = Instant.now().plusSeconds(3600);
		UUID caseId = UUID.randomUUID();

		var row = new ReportCaseRow(
				caseId,
				"RC-2026-0001",
				UUID.randomUUID(),
				"A".repeat(200),
				now.minusSeconds(7200),
				now,
				InternalCaseStatus.VERIFYING.name(),
				false,
				false,
				false,
				80,
				"HIGH",
				"Preliminary",
				null,
			"11",
			"267",
			"123 Street",
				UUID.randomUUID(),
				UUID.randomUUID(),
				null,
				2,
				now);

		var pending = evidence(caseId, "pending.jpg", EvidenceUploadStatus.PendingUpload, expiresAt);
		var uploaded = evidence(caseId, "done.jpg", EvidenceUploadStatus.Uploaded, null);
		var deleted = evidence(caseId, "removed.jpg", EvidenceUploadStatus.Deleted, null);

		var summary = new EvidenceSummaryResponse(2, 1, 1, 0);
		var timeline = List.of(new PublicTimelineEntry(
				PublicCaseStatus.RECEIVED, "Your report has been received.", now.minusSeconds(3600)));

		var response = mapper.toCitizenDetail(row, List.of(pending, uploaded, deleted), summary, timeline, null);

		assertThat(response.publicStatus()).isEqualTo(PublicCaseStatus.UNDER_REVIEW);
		assertThat(response.closureResult()).isNull();
		assertThat(response.descriptionSummary()).hasSize(160).endsWith("...");
		assertThat(response.location().provinceCode()).isEqualTo("11");
		assertThat(response.evidenceSummary()).isEqualTo(summary);
		assertThat(response.timeline()).isEqualTo(timeline);
		assertThat(response.evidence()).hasSize(2);
		assertThat(response.evidence().get(0).uploadExpiresAt()).isEqualTo(expiresAt);
		assertThat(response.evidence().get(1).uploadExpiresAt()).isNull();
	}

	@Test
	void internalDetailMapsCategoryLocationHistoryAndFiltersDeletedEvidence() {
		Instant now = Instant.parse("2026-01-15T10:00:00Z");
		Instant expiresAt = Instant.now().plusSeconds(3600);
		UUID caseId = UUID.randomUUID();

		var reportCase = new ReportCaseRow(
				caseId,
				"RC-2026-0001",
				UUID.randomUUID(),
				"Internal detail description",
				now.minusSeconds(7200),
				now,
				InternalCaseStatus.VERIFYING.name(),
				true,
				false,
				true,
				80,
				"HIGH",
				"Preliminary",
				null,
			"12",
			"7948",
			"456 Officer Street",
				UUID.randomUUID(),
				UUID.randomUUID(),
				null,
				3,
				now);

		var detailRow = new ReportCaseWithCategoryRow(
				reportCase, "DRUGS", "Ma túy", "officer.demo", "CAP Phường Bến Thành", "CAP Phường Xóm Chiếu");
		var pending = evidence(caseId, "pending.jpg", EvidenceUploadStatus.PendingUpload, expiresAt);
		var uploaded = evidence(caseId, "done.jpg", EvidenceUploadStatus.Uploaded, null);
		var deleted = evidence(caseId, "removed.jpg", EvidenceUploadStatus.Deleted, null);
		var summary = new EvidenceSummaryResponse(2, 1, 1, 0);
		var activityLog = List.of(new CaseEventView(
				UUID.randomUUID(),
				caseId,
				"STATUS_CHANGED",
				"Đổi trạng thái",
				"Trạng thái thay đổi từ Mới sang Đang xác minh",
				"officer.demo",
				"Cán bộ",
				now,
				"status-change",
				"INFO",
				List.of(
						new CaseEventView.DetailItem("Từ", "Mới"),
						new CaseEventView.DetailItem("Sang", "Đang xác minh"),
						new CaseEventView.DetailItem("Lý do", "Start review")),
				"NEW",
				"VERIFYING"));

		var response = mapper.toInternalDetail(detailRow, List.of(pending, uploaded, deleted), summary, activityLog, List.of());

		assertThat(response.categoryCode()).isEqualTo("DRUGS");
		assertThat(response.urgencyLevel()).isEqualTo("HIGH");
		assertThat(response.location().wardCode()).isEqualTo("7948");
		assertThat(response.version()).isEqualTo(3);
		assertThat(response.primaryOfficerUsername()).isEqualTo("officer.demo");
		assertThat(response.handlingUnitName()).isEqualTo("CAP Phường Bến Thành");
		assertThat(response.receivingUnitName()).isEqualTo("CAP Phường Xóm Chiếu");
		assertThat(response.evidenceSummary()).isEqualTo(summary);
		assertThat(response.activityLog()).isEqualTo(activityLog);
		assertThat(response.evidence()).hasSize(2);
		assertThat(response.evidence().get(0).uploadExpiresAt()).isEqualTo(expiresAt);
	}

	private static EvidenceFileEntity evidence(
			UUID caseId, String fileName, EvidenceUploadStatus status, Instant expiresAt) {
		var entity = new EvidenceFileEntity();
		entity.setId(UUID.randomUUID());
		entity.setFriendlyEvidenceId(fileName);
		entity.setCaseId(caseId);
		entity.setFileName(fileName);
		entity.setFileType("image");
		entity.setMimeType("image/jpeg");
		entity.setFileSize(1024);
		entity.setStorageBucket("evidence");
		entity.setStorageKey("key");
		entity.setUploadStatus(status);
		entity.setUploadExpiresAt(expiresAt);
		entity.setCreatedAt(Instant.now());
		entity.setUpdatedAt(Instant.now());
		return entity;
	}
}
