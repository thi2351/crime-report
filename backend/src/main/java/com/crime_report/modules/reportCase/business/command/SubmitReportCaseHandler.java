package com.crime_report.modules.reportCase.business.command;

import com.crime_report.modules.anonymity.business.command.EncryptReporterIdentityCommand;
import com.crime_report.modules.anonymity.business.command.EncryptReporterIdentityHandler;
import com.crime_report.modules.auth.service.CitizenProfileService;
import com.crime_report.modules.auth.service.CurrentUserService;
import com.crime_report.modules.evidence.domain.EvidenceUploaderType;
import com.crime_report.modules.evidence.service.EvidenceUploadOrchestrator;
import com.crime_report.modules.location.service.LocationReferenceValidator;
import com.crime_report.modules.reportCase.docEntities.repository.CaseStatusHistoryJdbcRepository;
import com.crime_report.modules.reportCase.docEntities.repository.CitizenCaseLinkJdbcRepository;
import com.crime_report.modules.reportCase.docEntities.repository.CrimeCategoryJpaRepository;
import com.crime_report.modules.reportCase.docEntities.repository.ReportCaseJdbcRepository;
import com.crime_report.modules.reportCase.domain.InternalCaseStatus;
import com.crime_report.modules.reportCase.domain.PublicStatusMapper;
import com.crime_report.modules.reportCase.service.ReportCaseInsertService;
import com.crime_report.modules.urgencyscoring.domain.RuleBasedUrgencyScorer;
import com.crime_report.modules.urgencyscoring.domain.UrgencyLevel;
import com.crime_report.shared.exception.Errors;
import com.crime_report.shared.job.JobPayload;
import com.crime_report.shared.job.JobQueue;
import com.crime_report.shared.job.JobType;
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
	private final CaseStatusHistoryJdbcRepository caseStatusHistoryRepository;
	private final EncryptReporterIdentityHandler encryptReporterIdentityHandler;
	private final EvidenceUploadOrchestrator evidenceUploadOrchestrator;
	private final JobQueue jobQueue;
	private final CurrentUserService currentUserService;
	private final CitizenProfileService citizenProfileService;
	private final LocationReferenceValidator locationReferenceValidator;

	public SubmitReportCaseHandler(
			CrimeCategoryJpaRepository categoryRepository,
			ReportCaseInsertService reportCaseInsertService,
			CitizenCaseLinkJdbcRepository citizenCaseLinkRepository,
			CaseStatusHistoryJdbcRepository caseStatusHistoryRepository,
			EncryptReporterIdentityHandler encryptReporterIdentityHandler,
			EvidenceUploadOrchestrator evidenceUploadOrchestrator,
			JobQueue jobQueue,
			CurrentUserService currentUserService,
			CitizenProfileService citizenProfileService,
			LocationReferenceValidator locationReferenceValidator) {
		this.categoryRepository = categoryRepository;
		this.reportCaseInsertService = reportCaseInsertService;
		this.citizenCaseLinkRepository = citizenCaseLinkRepository;
		this.caseStatusHistoryRepository = caseStatusHistoryRepository;
		this.encryptReporterIdentityHandler = encryptReporterIdentityHandler;
		this.evidenceUploadOrchestrator = evidenceUploadOrchestrator;
		this.jobQueue = jobQueue;
		this.currentUserService = currentUserService;
		this.citizenProfileService = citizenProfileService;
		this.locationReferenceValidator = locationReferenceValidator;
	}

	@Transactional
	@PreAuthorize("hasAuthority('report_case:submit_own')")
	public SubmitReportCaseResult handle(SubmitReportCaseCommand command) {
		var citizen = currentUserService.requireCurrentUser();
		// Ensure the citizen has a complete contact profile so police can reach them; the
		// profile is read at decrypt time (Story 3.2), not stored on the case at submit.
		citizenProfileService.requireContactProfile(citizen.id());

		var category = categoryRepository.findByCode(command.categoryCode())
				.filter(c -> c.isActive() && c.getDeletedAt() == null)
				.orElseThrow(() -> Errors.badRequest(Errors.UNKNOWN_CRIME_CATEGORY));

		var location = locationReferenceValidator.requireValid(command.provinceCode(), command.wardCode());

		UUID reporterIdentityId = encryptReporterIdentityHandler.handle(
				new EncryptReporterIdentityCommand(citizen.id()));

		int urgencyScore = RuleBasedUrgencyScorer.calculate(command.urgencyAnswers());
		UrgencyLevel urgencyLevel = RuleBasedUrgencyScorer.toLevel(urgencyScore);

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
						command.urgencyAnswers().hasWeapon(),
						command.urgencyAnswers().isHappeningNow(),
						command.urgencyAnswers().hasInjuredPeople(),
						urgencyScore,
						urgencyLevel.name(),
						"Preliminary",
						location.provinceCode(),
						location.wardCode(),
						command.addressText(),
						command.longitude(),
						command.latitude(),
						reporterIdentityId,
						1,
						now,
						now));

		citizenCaseLinkRepository.insert(command.subjectLookupKey(), caseId, now);

		caseStatusHistoryRepository.insert(
				UUID.randomUUID(),
				caseId,
				null,
				InternalCaseStatus.NEW.name(),
				null,
				null,
				now);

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
						.map(u -> new SubmitReportCaseResult.EvidenceUploadUrl(u.evidenceId(), u.uploadUrl()))
						.toList();

		jobQueue.enqueue(new JobPayload(JobType.PROCESS_URGENCY_SCORE, caseId.toString(), null));
		jobQueue.enqueue(new JobPayload(JobType.DISPATCH_CASE, caseId.toString(), null));

		var publicStatus = PublicStatusMapper.toPublic(InternalCaseStatus.NEW);
		return new SubmitReportCaseResult(
				caseId,
				caseCode,
				publicStatus,
				PublicStatusMapper.publicMessage(publicStatus),
				uploadUrls);
	}
}
