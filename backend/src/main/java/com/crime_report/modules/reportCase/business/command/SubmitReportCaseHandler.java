package com.crime_report.modules.reportCase.business.command;

import com.crime_report.shared.exception.ReportCaseErrors;

import com.crime_report.modules.anonymity.business.command.EncryptReporterIdentityCommand;
import com.crime_report.modules.anonymity.business.command.EncryptReporterIdentityHandler;
import com.crime_report.modules.auth.service.CitizenProfileService;
import com.crime_report.modules.auth.service.CurrentUserService;
import com.crime_report.modules.evidence.domain.EvidenceUploaderType;
import com.crime_report.modules.evidence.service.EvidenceUploadOrchestrator;
import com.crime_report.modules.location.service.LocationReferenceValidator;
import com.crime_report.modules.reportCase.docEntities.repository.CitizenCaseLinkJdbcRepository;
import com.crime_report.modules.reportCase.docEntities.repository.CrimeCategoryJpaRepository;
import com.crime_report.modules.reportCase.docEntities.repository.ReportCaseJdbcRepository;
import com.crime_report.modules.reportCase.domain.InternalCaseStatus;
import com.crime_report.modules.reportCase.domain.PublicStatusMapper;
import com.crime_report.modules.reportCase.service.CaseActivityRecorder;
import com.crime_report.modules.reportCase.service.PostSubmitDispatchEnqueuer;
import com.crime_report.modules.reportCase.service.ReportCaseInsertService;
import com.crime_report.modules.urgencyscoring.domain.UrgencyAnswerMaps;
import com.crime_report.modules.urgencyscoring.service.UrgencyScoringService;
import com.crime_report.shared.exception.Errors;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class SubmitReportCaseHandler {

	private final CrimeCategoryJpaRepository categoryRepository;
	private final ReportCaseInsertService reportCaseInsertService;
	private final CitizenCaseLinkJdbcRepository citizenCaseLinkRepository;
	private final CaseActivityRecorder activityRecorder;
	private final EncryptReporterIdentityHandler encryptReporterIdentityHandler;
	private final EvidenceUploadOrchestrator evidenceUploadOrchestrator;
	private final CurrentUserService currentUserService;
	private final CitizenProfileService citizenProfileService;
	private final LocationReferenceValidator locationReferenceValidator;
	private final PostSubmitDispatchEnqueuer postSubmitDispatchEnqueuer;
	private final UrgencyScoringService urgencyScoringService;

	public SubmitReportCaseHandler(
			CrimeCategoryJpaRepository categoryRepository,
			ReportCaseInsertService reportCaseInsertService,
			CitizenCaseLinkJdbcRepository citizenCaseLinkRepository,
			CaseActivityRecorder activityRecorder,
			EncryptReporterIdentityHandler encryptReporterIdentityHandler,
			EvidenceUploadOrchestrator evidenceUploadOrchestrator,
			CurrentUserService currentUserService,
			CitizenProfileService citizenProfileService,
			LocationReferenceValidator locationReferenceValidator,
			PostSubmitDispatchEnqueuer postSubmitDispatchEnqueuer,
			UrgencyScoringService urgencyScoringService) {
		this.categoryRepository = categoryRepository;
		this.reportCaseInsertService = reportCaseInsertService;
		this.citizenCaseLinkRepository = citizenCaseLinkRepository;
		this.activityRecorder = activityRecorder;
		this.encryptReporterIdentityHandler = encryptReporterIdentityHandler;
		this.evidenceUploadOrchestrator = evidenceUploadOrchestrator;
		this.currentUserService = currentUserService;
		this.citizenProfileService = citizenProfileService;
		this.locationReferenceValidator = locationReferenceValidator;
		this.postSubmitDispatchEnqueuer = postSubmitDispatchEnqueuer;
		this.urgencyScoringService = urgencyScoringService;
	}

	@Transactional
	@PreAuthorize("hasAuthority('report_case:submit_own')")
	public SubmitReportCaseResult handle(SubmitReportCaseCommand command) {
		var citizen = currentUserService.requireCurrentUser();
		// Ensure the citizen has a complete contact profile so police can reach them; the
		// profile is read at decrypt time (Story 3.2), not stored on the case at submit.
		citizenProfileService.requireContactProfile(citizen.id());

		if (!command.anonymityAcknowledged()) {
			throw Errors.badRequest(ReportCaseErrors.ANONYMITY_ACKNOWLEDGMENT_REQUIRED);
		}

		var category = categoryRepository.findByCode(command.categoryCode())
				.filter(c -> c.isActive() && c.getDeletedAt() == null)
				.orElseThrow(() -> Errors.badRequest(ReportCaseErrors.UNKNOWN_CRIME_CATEGORY));

		var location = locationReferenceValidator.requireValid(command.provinceCode(), command.wardCode());

		UUID reporterIdentityId = encryptReporterIdentityHandler.handle(
				new EncryptReporterIdentityCommand(citizen.id()));

		var scoring = urgencyScoringService.score(category, command.urgencyAnswers());
		int urgencyScore = scoring.score();
		String urgencyLevel = scoring.level().name();
		var answerMap = scoring.answers();

		UUID caseId = UUID.randomUUID();
		Instant now = Instant.now();
		String caseCode = reportCaseInsertService.insertWithUniqueCaseCode(generatedCaseCode ->
				new ReportCaseJdbcRepository.NewReportCase(
						caseId,
						generatedCaseCode,
						category.getId(),
						command.description(),
						command.occurredAt(),
						now,
						InternalCaseStatus.NEW.name(),
						urgencyScore,
						urgencyLevel,
						"Preliminary",
						UrgencyAnswerMaps.toJson(answerMap),
						location.provinceCode(),
						location.wardCode(),
						command.addressText(),
						command.longitude(),
						command.latitude(),
						reporterIdentityId,
						1,
						now,
						now,
						now));

		citizenCaseLinkRepository.insert(command.subjectLookupKey(), caseId, now);

		activityRecorder.recordCaseSubmitted(caseId, citizen.id(), now);

		List<SubmitReportCaseResult.EvidenceUploadUrl> uploadUrls =
				evidenceUploadOrchestrator.createPendingUploads(
						new EvidenceUploadOrchestrator.PendingUploadRequest(
								caseId,
								citizen.id(),
								EvidenceUploaderType.CITIZEN,
								true,
								command.evidenceFiles() == null ? List.of() : command.evidenceFiles().stream()
										.map(f -> new EvidenceUploadOrchestrator.EvidenceFileMetadata(
												f.fileName(), f.mimeType(), f.fileSize()))
										.toList()))
						.stream()
						.map(u -> new SubmitReportCaseResult.EvidenceUploadUrl(u.friendlyEvidenceId(), u.uploadUrl()))
						.toList();

		var publicStatus = PublicStatusMapper.toPublic(InternalCaseStatus.NEW);
		postSubmitDispatchEnqueuer.dispatchAfterCommit(caseId);
		return new SubmitReportCaseResult(
				caseId,
				caseCode,
				publicStatus,
				PublicStatusMapper.publicMessage(publicStatus),
				uploadUrls);
	}
}
