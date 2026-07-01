package com.crime_report.modules.reportCase.business.command;

import com.crime_report.modules.auth.domain.CurrentUser;
import com.crime_report.modules.auth.domain.RoleCode;
import com.crime_report.modules.auth.service.CurrentUserService;
import com.crime_report.modules.evidence.config.EvidenceUploadLimitsProperties;
import com.crime_report.modules.reportCase.docEntities.repository.CaseClosureResultJdbcRepository;
import com.crime_report.modules.reportCase.docEntities.repository.CaseRoutingRequestJdbcRepository;
import com.crime_report.modules.reportCase.docEntities.repository.ClosureAttachmentJdbcRepository;
import com.crime_report.modules.reportCase.docEntities.repository.ReportCaseJdbcRepository;
import com.crime_report.modules.reportCase.domain.CaseStatusTransition;
import com.crime_report.modules.reportCase.domain.ClosureAttachmentRow;
import com.crime_report.modules.reportCase.domain.ClosureAttachmentUploadStatus;
import com.crime_report.modules.reportCase.domain.InternalCaseStatus;
import com.crime_report.modules.caselocking.service.CaseMutationGuard;
import com.crime_report.modules.reportCase.service.CaseActivityRecorder;
import com.crime_report.modules.reportCase.service.ClosureCasePolicy;
import com.crime_report.modules.reportCase.service.ClosureResultConstants;
import com.crime_report.shared.exception.Errors;
import com.crime_report.shared.exception.EvidenceErrors;
import com.crime_report.shared.exception.ReportCaseErrors;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

@Service
public class CloseCaseHandler {

	private final CurrentUserService currentUserService;
	private final ClosureCasePolicy closureCasePolicy;
	private final CaseClosureResultJdbcRepository closureResultRepository;
	private final CaseRoutingRequestJdbcRepository routingRequestRepository;
	private final ClosureAttachmentJdbcRepository attachmentRepository;
	private final ReportCaseJdbcRepository reportCaseRepository;
	private final CaseActivityRecorder activityRecorder;
	private final CaseMutationGuard mutationGuard;
	private final EvidenceUploadLimitsProperties uploadLimits;

	public CloseCaseHandler(
			CurrentUserService currentUserService,
			ClosureCasePolicy closureCasePolicy,
			CaseClosureResultJdbcRepository closureResultRepository,
			CaseRoutingRequestJdbcRepository routingRequestRepository,
			ClosureAttachmentJdbcRepository attachmentRepository,
			ReportCaseJdbcRepository reportCaseRepository,
			CaseActivityRecorder activityRecorder,
			CaseMutationGuard mutationGuard,
			EvidenceUploadLimitsProperties uploadLimits) {
		this.currentUserService = currentUserService;
		this.closureCasePolicy = closureCasePolicy;
		this.closureResultRepository = closureResultRepository;
		this.routingRequestRepository = routingRequestRepository;
		this.attachmentRepository = attachmentRepository;
		this.reportCaseRepository = reportCaseRepository;
		this.activityRecorder = activityRecorder;
		this.mutationGuard = mutationGuard;
		this.uploadLimits = uploadLimits;
	}

	@Transactional
	@PreAuthorize("hasAuthority('report_case:change_status')")
	public void handle(CloseCaseCommand command) {
		var user = currentUserService.requireCurrentUser();
		var caseRow = closureCasePolicy.requireOpenCaseForClosure(user, command.caseId());
		mutationGuard.requireEditLockAllowed(command.caseId(), user.id(), command.lockToken());

		if (command.toStatus() != InternalCaseStatus.RESOLVED && command.toStatus() != InternalCaseStatus.SPAM) {
			throw Errors.badRequest(ReportCaseErrors.INVALID_INTERNAL_STATUS);
		}

		InternalCaseStatus fromStatus = caseRow.internalStatus();

		if (command.toStatus() == InternalCaseStatus.SPAM) {
			if (fromStatus == InternalCaseStatus.WAITING_FOR_TRANSFER
					|| routingRequestRepository.existsPendingByCaseId(command.caseId())) {
				throw Errors.badRequest(ReportCaseErrors.MARK_SPAM_WHILE_ROUTING_PENDING);
			}
			if (!user.hasRole(RoleCode.DUTY_OFFICER)
					&& !user.hasRole(RoleCode.INVESTIGATOR)
					&& !user.hasRole(RoleCode.COMMANDER)
					&& !user.hasRole(RoleCode.ADMIN)) {
				throw Errors.forbidden(ReportCaseErrors.MARK_SPAM_NOT_ALLOWED);
			}
		}

		if (closureResultRepository.hasActiveClosure(command.caseId())) {
			throw Errors.badRequest(ReportCaseErrors.CASE_ALREADY_CLOSED);
		}

		CaseStatusTransition.validateOrBadRequest(fromStatus, command.toStatus());

		String description;
		String fileName = null;
		String mimeType = null;
		Long fileSize = null;
		String storageBucket = null;
		String storageKey = null;

		if (command.toStatus() == InternalCaseStatus.SPAM) {
			description = ClosureResultConstants.SPAM_CITIZEN_DESCRIPTION;
		} else {
			description = normalizeDescription(command.description());
			var attachment = resolveAttachment(user, command.caseId(), command.attachmentId());
			boolean hasDescription = description != null && !description.isBlank();
			boolean hasFile = attachment != null;
			if (!hasDescription && !hasFile) {
				throw Errors.badRequest(ReportCaseErrors.CLOSURE_RESULT_REQUIRED);
			}
			if (attachment != null) {
				fileName = attachment.fileName();
				mimeType = attachment.mimeType();
				fileSize = attachment.fileSize();
				storageBucket = attachment.storageBucket();
				storageKey = attachment.storageKey();
			}
			if (description == null || description.isBlank()) {
				description = "";
			}
		}

		Instant now = Instant.now();
		int sequence = closureResultRepository.findMaxSequence(command.caseId()) + 1;
		UUID closureId = UUID.randomUUID();

		closureResultRepository.insert(
				closureId,
				command.caseId(),
				sequence,
				command.toStatus(),
				description,
				fromStatus,
				fileName,
				mimeType,
				fileSize,
				storageBucket,
				storageKey,
				user.id(),
				now);

		if (command.attachmentId() != null) {
			attachmentRepository.markLinked(command.attachmentId(), now);
		}

		reportCaseRepository.updateStatus(command.caseId(), command.toStatus(), command.version());

		activityRecorder.recordStatusChangedByOfficer(
				command.caseId(), user, fromStatus, command.toStatus(), null, now);
		activityRecorder.recordCaseClosed(
				command.caseId(),
				user,
				command.toStatus(),
				sequence,
				description,
				fileName != null,
				now);
	}

	private ClosureAttachmentRow resolveAttachment(
			CurrentUser user,
			UUID caseId,
			UUID attachmentId) {
		if (attachmentId == null) {
			return null;
		}
		var attachment = attachmentRepository.requireById(attachmentId);
		if (!attachment.caseId().equals(caseId)) {
			throw Errors.notFound(ReportCaseErrors.CLOSURE_ATTACHMENT_NOT_FOUND);
		}
		if (!attachment.uploadedBy().equals(user.id())) {
			throw Errors.forbidden(ReportCaseErrors.CLOSURE_ATTACHMENT_NOT_FOUND);
		}
		if (attachment.uploadStatus() != ClosureAttachmentUploadStatus.Uploaded) {
			throw Errors.badRequest(ReportCaseErrors.CLOSURE_ATTACHMENT_NOT_FOUND);
		}
		if (attachment.fileSize() > uploadLimits.getMaxFileSizeBytes()) {
			throw Errors.badRequest(EvidenceErrors.EVIDENCE_FILE_TOO_LARGE);
		}
		return attachment;
	}

	private static String normalizeDescription(String raw) {
		if (raw == null) {
			return null;
		}
		String trimmed = raw.trim();
		return trimmed.isEmpty() ? null : trimmed;
	}
}
