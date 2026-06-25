package com.crime_report.modules.evidence.business.query;

import com.crime_report.modules.auth.domain.RoleCode;
import com.crime_report.modules.auth.service.CaseAccessPolicy;
import com.crime_report.modules.auth.service.CurrentUserService;
import com.crime_report.modules.evidence.docEntities.repository.EvidenceFileJpaRepository;
import com.crime_report.modules.evidence.domain.EvidenceUploadStatus;
import com.crime_report.modules.evidence.service.EvidenceStorageService;
import com.crime_report.modules.evidence.service.StoredObjectContent;
import com.crime_report.modules.reportCase.docEntities.repository.ReportCaseJdbcRepository;
import com.crime_report.modules.reportCase.service.CaseAccessAuditLogger;
import com.crime_report.shared.exception.ErrorItem;
import com.crime_report.shared.exception.Errors;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class GetEvidenceContentHandler {

	private final EvidenceFileJpaRepository evidenceRepository;
	private final ReportCaseJdbcRepository reportCaseRepository;
	private final CurrentUserService currentUserService;
	private final CaseAccessPolicy caseAccessPolicy;
	private final CaseAccessAuditLogger accessAuditLogger;
	private final EvidenceStorageService storageService;

	public GetEvidenceContentHandler(
			EvidenceFileJpaRepository evidenceRepository,
			ReportCaseJdbcRepository reportCaseRepository,
			CurrentUserService currentUserService,
			CaseAccessPolicy caseAccessPolicy,
			CaseAccessAuditLogger accessAuditLogger,
			EvidenceStorageService storageService) {
		this.evidenceRepository = evidenceRepository;
		this.reportCaseRepository = reportCaseRepository;
		this.currentUserService = currentUserService;
		this.caseAccessPolicy = caseAccessPolicy;
		this.accessAuditLogger = accessAuditLogger;
		this.storageService = storageService;
	}

	@Transactional(readOnly = true)
	@PreAuthorize("hasAuthority('report_case:read_own') or hasAuthority('report_case:read')")
	public GetEvidenceContentResult handle(UUID evidenceId) {
		var user = currentUserService.requireCurrentUser();
		var evidence = evidenceRepository.findById(evidenceId)
				.orElseThrow(() -> Errors.notFound(Errors.EVIDENCE_NOT_FOUND));

		if (evidence.getUploadStatus() != EvidenceUploadStatus.Uploaded) {
			throw Errors.forbidden(new ErrorItem("evidence", "not_viewable", "Evidence is not available for viewing"));
		}

		var caseRow = reportCaseRepository.requireById(evidence.getCaseId());
		caseAccessPolicy.requireCanViewEvidenceContent(user, caseRow, evidence.isVisibleToCitizen());

		if (!user.hasRole(RoleCode.CITIZEN)) {
			accessAuditLogger.logInternalEvidenceContentAccess(
					user, caseRow.id(), evidenceId, caseRow.caseCode());
		}

		StoredObjectContent content = storageService.openObject(evidence.getStorageKey())
				.orElseThrow(() -> Errors.notFound(new ErrorItem("evidence", "file_missing", "Evidence file not found in storage")));

		long contentLength = content.contentLength() > 0
				? content.contentLength()
				: evidence.getFileSize();

		return new GetEvidenceContentResult(
				evidence.getFileName(),
				evidence.getMimeType(),
				contentLength,
				content);
	}
}
