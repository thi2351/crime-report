package com.crime_report.modules.reportCase.lifecycle;

import java.time.Instant;
import java.util.List;
import org.springframework.stereotype.Component;
import com.crime_report.modules.evidence.docentities.EvidenceFileEntity;
import com.crime_report.modules.evidence.domain.EvidenceUploadStatus;
import com.crime_report.modules.reportCase.closure.CaseClosureResultRow;
import com.crime_report.modules.reportCase.lifecycle.PublicStatusMapper;
import com.crime_report.modules.reportCase.lifecycle.ReportCaseRow;
import com.crime_report.modules.reportCase.lifecycle.ReportCaseWithCategoryRow;
import com.crime_report.modules.reportCase.lifecycle.CaseStaffMemberResponse;
import com.crime_report.modules.reportCase.lifecycle.CitizenReportCaseDetailResponse;
import com.crime_report.modules.reportCase.lifecycle.CitizenReportCaseSummaryResponse;
import com.crime_report.modules.reportCase.closure.ClosureResultResponse;
import com.crime_report.modules.reportCase.lifecycle.EvidenceSummaryResponse;
import com.crime_report.modules.reportCase.lifecycle.InternalReportCaseDetailResponse;
import com.crime_report.modules.reportCase.lifecycle.InternalReportCaseSummaryResponse;
import com.crime_report.modules.reportCase.activity.CaseEventView;
import com.crime_report.modules.reportCase.lifecycle.NormalizedLocationResponse;
import com.crime_report.modules.reportCase.activity.PublicTimelineEntry;

@Component
public class ReportCaseResponseMapper {

	public CitizenReportCaseSummaryResponse toCitizenSummary(
			ReportCaseWithCategoryRow row,
			EvidenceSummaryResponse evidenceSummary) {
		var reportCase = row.reportCase();
		var publicStatus = PublicStatusMapper.toPublic(reportCase.internalStatus());
		return new CitizenReportCaseSummaryResponse(
				reportCase.caseCode(),
				publicStatus,
				PublicStatusMapper.publicMessage(publicStatus),
				reportCase.reportedAt(),
				row.categoryCode(),
				row.categoryName(),
				summarizeDescription(reportCase.description()),
				evidenceSummary);
	}

	public CitizenReportCaseDetailResponse toCitizenDetail(
			ReportCaseRow row,
			List<EvidenceFileEntity> evidence,
			EvidenceSummaryResponse evidenceSummary,
			List<PublicTimelineEntry> timeline,
			ClosureResultResponse closureResult) {
		var publicStatus = PublicStatusMapper.toPublic(row.internalStatus());
		return new CitizenReportCaseDetailResponse(
				row.caseCode(),
				publicStatus,
				PublicStatusMapper.publicMessage(publicStatus),
				row.description(),
				summarizeDescription(row.description()),
				row.occurredAt(),
				row.reportedAt(),
				toLocation(row),
				timeline,
				evidenceSummary,
				evidence.stream()
						.filter(e -> e.getUploadStatus() != EvidenceUploadStatus.Deleted)
						.map(ReportCaseResponseMapper::toCitizenEvidenceItem)
						.toList(),
				closureResult);
	}

	public ClosureResultResponse toClosureResult(CaseClosureResultRow row) {
		return new ClosureResultResponse(row.descriptionText(), row.fileName(), row.hasFile());
	}

	public InternalReportCaseSummaryResponse toInternalSummary(ReportCaseWithCategoryRow row) {
		var reportCase = row.reportCase();
		return new InternalReportCaseSummaryResponse(
				reportCase.id(),
				reportCase.caseCode(),
				reportCase.status(),
				reportCase.urgencyLevel(),
				reportCase.urgencyScore(),
				reportCase.urgencyStatus(),
				row.categoryCode(),
				row.categoryName(),
				summarizeDescription(reportCase.description()),
				reportCase.provinceCode(),
				reportCase.wardCode(),
				reportCase.reportedAt(),
				reportCase.hasWeapon(),
				reportCase.isHappeningNow(),
				reportCase.hasInjuredPeople(),
				reportCase.handlingUnitId(),
				reportCase.primaryOfficerId(),
				row.primaryOfficerUsername(),
				row.handlingUnitName());
	}

	public InternalReportCaseDetailResponse toInternalDetail(
			ReportCaseWithCategoryRow row,
			List<EvidenceFileEntity> evidence,
			EvidenceSummaryResponse evidenceSummary,
			List<CaseEventView> activityLog,
			List<CaseStaffMemberResponse> caseStaff) {
		var reportCase = row.reportCase();
		return new InternalReportCaseDetailResponse(
				reportCase.id(),
				reportCase.caseCode(),
				reportCase.status(),
				row.categoryCode(),
				row.categoryName(),
				reportCase.description(),
				reportCase.occurredAt(),
				reportCase.reportedAt(),
				reportCase.hasWeapon(),
				reportCase.isHappeningNow(),
				reportCase.hasInjuredPeople(),
				reportCase.urgencyScore(),
				reportCase.urgencyLevel(),
				reportCase.urgencyStatus(),
				toLocation(reportCase),
				reportCase.handlingUnitId(),
				reportCase.primaryOfficerId(),
				reportCase.receivingUnitId(),
				row.primaryOfficerUsername(),
				row.handlingUnitName(),
				row.receivingUnitName(),
				reportCase.version(),
				evidenceSummary,
				activityLog,
				evidence.stream()
						.filter(e -> e.getUploadStatus() != EvidenceUploadStatus.Deleted)
						.map(ReportCaseResponseMapper::toInternalEvidenceItem)
						.toList(),
				caseStaff);
	}

	private static NormalizedLocationResponse toLocation(ReportCaseRow row) {
		return new NormalizedLocationResponse(
				row.provinceCode(), row.wardCode(), row.addressText());
	}

	private static InternalReportCaseDetailResponse.EvidenceItem toInternalEvidenceItem(EvidenceFileEntity evidence) {
		return new InternalReportCaseDetailResponse.EvidenceItem(
				evidence.getId(),
				evidence.getFriendlyEvidenceId(),
				evidence.getFileName(),
				evidence.getMimeType(),
				evidence.getUploadStatus().name(),
				evidence.getFileSize(),
				pendingUploadExpiresAt(evidence),
				evidence.isVisibleToCitizen(),
				evidence.getUploaderType().name());
	}

	private static CitizenReportCaseDetailResponse.EvidenceItem toCitizenEvidenceItem(EvidenceFileEntity evidence) {
		return new CitizenReportCaseDetailResponse.EvidenceItem(
				evidence.getFriendlyEvidenceId(),
				evidence.getFileName(),
				evidence.getMimeType(),
				evidence.getUploadStatus().name(),
				pendingUploadExpiresAt(evidence));
	}

	private static Instant pendingUploadExpiresAt(EvidenceFileEntity evidence) {
		if (evidence.getUploadStatus() != EvidenceUploadStatus.PendingUpload) {
			return null;
		}
		Instant expiresAt = evidence.getUploadExpiresAt();
		if (expiresAt == null || !expiresAt.isAfter(Instant.now())) {
			return null;
		}
		return expiresAt;
	}

	private static String summarizeDescription(String description) {
		if (description == null) {
			return "";
		}
		return description.length() <= 160 ? description : description.substring(0, 157) + "...";
	}
}
