package com.crime_report.modules.reportCase.controller;

import com.crime_report.modules.anonymity.service.SubjectLookupKeyDeriver;
import com.crime_report.modules.auth.service.CurrentUserService;
import com.crime_report.modules.reportCase.business.command.SubmitReportCaseHandler;
import com.crime_report.modules.reportCase.business.command.SubmitReportCaseResult;
import com.crime_report.modules.reportCase.business.query.GetCitizenClosureFileContentHandler;
import com.crime_report.modules.reportCase.business.query.GetCitizenReportCaseDetailQueryHandler;
import com.crime_report.modules.reportCase.business.query.GetCitizenReportCasesQuery;
import com.crime_report.modules.reportCase.business.query.GetCitizenReportCasesQueryHandler;
import com.crime_report.modules.reportCase.domain.PublicCaseStatus;
import com.crime_report.modules.reportCase.webModels.CitizenReportCaseDetailResponse;
import com.crime_report.modules.reportCase.webModels.CitizenReportCaseSummaryResponse;
import com.crime_report.modules.reportCase.webModels.SubmitReportCaseRequest;
import com.crime_report.modules.urgencyscoring.business.query.GetCitizenUrgencyCriteriaQueryHandler;
import com.crime_report.modules.urgencyscoring.webModels.CitizenUrgencyCriterionResponse;
import com.crime_report.shared.pagination.PageRequest;
import com.crime_report.shared.pagination.PageResponse;
import com.crime_report.shared.pagination.SortDirection;
import jakarta.validation.Valid;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;

import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * HTTP gate: {@code SecurityConfig} requires role {@code CITIZEN} for {@code /api/citizen/**}.
 * Fine-grained {@code @PreAuthorize} is enforced on handlers; documented per endpoint below.
 */
@RestController
@RequestMapping("/api/citizen/report-cases")
public class CitizenReportCaseController {

	private final SubmitReportCaseHandler submitHandler;
	private final GetCitizenReportCasesQueryHandler listHandler;
	private final GetCitizenReportCaseDetailQueryHandler detailHandler;
	private final GetCitizenClosureFileContentHandler closureFileHandler;
	private final CurrentUserService currentUserService;
	private final SubjectLookupKeyDeriver subjectLookupKeyDeriver;
	private final GetCitizenUrgencyCriteriaQueryHandler urgencyCriteriaHandler;

	public CitizenReportCaseController(
			SubmitReportCaseHandler submitHandler,
			GetCitizenReportCasesQueryHandler listHandler,
			GetCitizenReportCaseDetailQueryHandler detailHandler,
			GetCitizenClosureFileContentHandler closureFileHandler,
			CurrentUserService currentUserService,
			SubjectLookupKeyDeriver subjectLookupKeyDeriver,
			GetCitizenUrgencyCriteriaQueryHandler urgencyCriteriaHandler) {
		this.submitHandler = submitHandler;
		this.listHandler = listHandler;
		this.detailHandler = detailHandler;
		this.closureFileHandler = closureFileHandler;
		this.currentUserService = currentUserService;
		this.subjectLookupKeyDeriver = subjectLookupKeyDeriver;
		this.urgencyCriteriaHandler = urgencyCriteriaHandler;
	}

	/** PreAuthorize (handler): {@code hasAuthority('report_case:submit_own')} — {@link GetCitizenUrgencyCriteriaQueryHandler} */
	@GetMapping("/urgency-criteria")
	public List<CitizenUrgencyCriterionResponse> urgencyCriteria(@RequestParam String categoryCode) {
		return urgencyCriteriaHandler.handle(categoryCode);
	}

	/** PreAuthorize (handler): {@code hasAuthority('report_case:submit_own')} — {@link SubmitReportCaseHandler} */
	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	public SubmitReportCaseResult submit(@Valid @RequestBody SubmitReportCaseRequest request) {
		var citizen = currentUserService.requireCurrentUser();
		String lookupKey = subjectLookupKeyDeriver.compute(citizen.id());
		return submitHandler.handle(request.toCommand(lookupKey));
	}

	/** PreAuthorize (handler): {@code hasAuthority('report_case:read_own')} — {@link GetCitizenReportCasesQueryHandler} */
	@GetMapping
	public PageResponse<CitizenReportCaseSummaryResponse> list(
			@RequestParam(defaultValue = "0") int page,
			@RequestParam(defaultValue = "20") int size,
			@RequestParam(defaultValue = "desc") String sortDirection,
			@RequestParam(required = false) PublicCaseStatus status) {
		return listHandler.handle(new GetCitizenReportCasesQuery(
				PageRequest.of(page, size),
				SortDirection.from(sortDirection),
				status));
	}

	/** PreAuthorize (handler): {@code hasAuthority('report_case:read_own')} — {@link GetCitizenReportCaseDetailQueryHandler} */
	@GetMapping("/{caseCode}")
	public CitizenReportCaseDetailResponse detail(@PathVariable String caseCode) {
		return detailHandler.handle(caseCode);
	}

	/** PreAuthorize (handler): {@code hasAuthority('report_case:read_own')} — {@link GetCitizenClosureFileContentHandler} */
	@GetMapping("/{caseCode}/closure-file")
	public ResponseEntity<StreamingResponseBody> closureFile(@PathVariable String caseCode) {
		var result = closureFileHandler.handle(caseCode);
		MediaType mediaType = MediaType.parseMediaType(
				result.mimeType() != null && !result.mimeType().isBlank()
						? result.mimeType()
						: MediaType.APPLICATION_OCTET_STREAM_VALUE);
		HttpHeaders headers = new HttpHeaders();
		headers.setContentType(mediaType);
		headers.setContentDisposition(ContentDisposition.attachment()
				.filename(result.fileName(), StandardCharsets.UTF_8)
				.build());
		if (result.contentLength() > 0) {
			headers.setContentLength(result.contentLength());
		}
		return ResponseEntity.ok()
				.headers(headers)
				.body(out -> {
					try (var in = result.content().inputStream()) {
						in.transferTo(out);
					}
				});
	}
}
