package com.crime_report.modules.reportCase.business.query;

import com.crime_report.modules.auth.service.CaseAccessPolicy;
import com.crime_report.modules.auth.service.CurrentUserService;
import com.crime_report.modules.evidence.service.EvidenceStorageService;
import com.crime_report.modules.evidence.service.StoredObjectContent;
import com.crime_report.modules.reportCase.docEntities.repository.CaseClosureResultJdbcRepository;
import com.crime_report.modules.reportCase.docEntities.repository.ReportCaseJdbcRepository;
import com.crime_report.modules.reportCase.domain.CaseClosureResultRow;
import com.crime_report.shared.exception.ErrorItem;
import com.crime_report.shared.exception.Errors;
import com.crime_report.shared.exception.ReportCaseErrors;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class GetCitizenClosureFileContentHandler {

	private final ReportCaseJdbcRepository reportCaseRepository;
	private final CaseClosureResultJdbcRepository closureResultRepository;
	private final CurrentUserService currentUserService;
	private final CaseAccessPolicy caseAccessPolicy;
	private final EvidenceStorageService storageService;

	public GetCitizenClosureFileContentHandler(
			ReportCaseJdbcRepository reportCaseRepository,
			CaseClosureResultJdbcRepository closureResultRepository,
			CurrentUserService currentUserService,
			CaseAccessPolicy caseAccessPolicy,
			EvidenceStorageService storageService) {
		this.reportCaseRepository = reportCaseRepository;
		this.closureResultRepository = closureResultRepository;
		this.currentUserService = currentUserService;
		this.caseAccessPolicy = caseAccessPolicy;
		this.storageService = storageService;
	}

	@Transactional(readOnly = true)
	@PreAuthorize("hasAuthority('report_case:read_own')")
	public ClosureFileContentResult handle(String caseCode) {
		var user = currentUserService.requireCurrentUser();
		var caseRow = reportCaseRepository.requireByCaseCode(caseCode);
		caseAccessPolicy.requireCaseOwner(user, caseRow.id());

		if (!caseRow.internalStatus().isClosedForEvidenceUpload()) {
			throw Errors.badRequest(ReportCaseErrors.CASE_NOT_CLOSED);
		}

		CaseClosureResultRow closure = closureResultRepository.findActiveByCaseId(caseRow.id())
				.orElseThrow(() -> Errors.notFound(ReportCaseErrors.CLOSURE_RESULT_NOT_FOUND));

		if (!closure.hasFile()) {
			throw Errors.notFound(new ErrorItem("closure", "file_missing", "Closure result has no file"));
		}

		StoredObjectContent content = storageService.openObject(closure.storageKey())
				.orElseThrow(() -> Errors.notFound(new ErrorItem("closure", "file_missing", "Closure file not found in storage")));

		long contentLength = content.contentLength() > 0
				? content.contentLength()
				: closure.fileSize() != null ? closure.fileSize() : 0L;

		return new ClosureFileContentResult(
				closure.fileName(),
				closure.mimeType(),
				contentLength,
				content);
	}

	public record ClosureFileContentResult(
			String fileName,
			String mimeType,
			long contentLength,
			StoredObjectContent content) {
	}
}
