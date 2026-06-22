package com.crime_report.modules.evidence.business.query;

import com.crime_report.modules.auth.service.CaseAccessPolicy;
import com.crime_report.modules.auth.service.CurrentUserService;
import com.crime_report.modules.evidence.docEntities.repository.EvidenceFileJpaRepository;
import com.crime_report.modules.evidence.domain.EvidenceUploaderType;
import com.crime_report.modules.evidence.domain.EvidenceUploadStatus;
import com.crime_report.modules.evidence.service.EvidenceStorageService;
import com.crime_report.modules.evidence.service.StoredObjectContent;
import com.crime_report.shared.exception.ErrorItem;
import com.crime_report.shared.exception.Errors;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class GetCitizenEvidenceContentHandler {

	private final EvidenceFileJpaRepository evidenceRepository;
	private final CurrentUserService currentUserService;
	private final CaseAccessPolicy caseAccessPolicy;
	private final EvidenceStorageService storageService;

	public GetCitizenEvidenceContentHandler(
			EvidenceFileJpaRepository evidenceRepository,
			CurrentUserService currentUserService,
			CaseAccessPolicy caseAccessPolicy,
			EvidenceStorageService storageService) {
		this.evidenceRepository = evidenceRepository;
		this.currentUserService = currentUserService;
		this.caseAccessPolicy = caseAccessPolicy;
		this.storageService = storageService;
	}

	@Transactional(readOnly = true)
	@PreAuthorize("hasAuthority('report_case:read_own')")
	public GetCitizenEvidenceContentResult handle(UUID evidenceId) {
		var user = currentUserService.requireCurrentUser();
		var evidence = evidenceRepository.findById(evidenceId)
				.orElseThrow(() -> Errors.notFound(Errors.EVIDENCE_NOT_FOUND));

		if (!evidence.isVisibleToCitizen()) {
			throw Errors.notFound(Errors.EVIDENCE_NOT_FOUND);
		}

		if (evidence.getUploaderType() != EvidenceUploaderType.CITIZEN) {
			throw Errors.notFound(Errors.EVIDENCE_NOT_FOUND);
		}

		if (evidence.getUploadStatus() != EvidenceUploadStatus.Uploaded) {
			throw Errors.forbidden(new ErrorItem("evidence", "not_viewable", "Evidence is not available for viewing"));
		}

		caseAccessPolicy.requireCaseOwner(user, evidence.getCaseId());

		StoredObjectContent content = storageService.openObject(evidence.getStorageKey())
				.orElseThrow(() -> Errors.notFound(new ErrorItem("evidence", "file_missing", "Evidence file not found in storage")));

		long contentLength = content.contentLength() > 0
				? content.contentLength()
				: evidence.getFileSize();

		return new GetCitizenEvidenceContentResult(
				evidence.getFileName(),
				evidence.getMimeType(),
				contentLength,
				content);
	}
}
