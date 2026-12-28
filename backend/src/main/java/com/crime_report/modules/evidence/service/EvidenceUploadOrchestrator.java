package com.crime_report.modules.evidence.service;

import com.crime_report.shared.exception.EvidenceErrors;

import com.crime_report.modules.evidence.docentities.EvidenceFileEntity;
import com.crime_report.modules.evidence.docentities.repository.EvidenceFileJpaRepository;
import com.crime_report.modules.evidence.domain.EvidenceUploaderType;
import com.crime_report.modules.evidence.domain.EvidenceUploadStatus;
import com.crime_report.modules.reportCase.lifecycle.ReportCaseRow;
import com.crime_report.shared.exception.Errors;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
public class EvidenceUploadOrchestrator {

	public record EvidenceFileMetadata(String fileName, String mimeType, long fileSize) {
	}

	public record EvidenceUploadUrl(String friendlyEvidenceId, String uploadUrl) {
	}

	public record PendingUploadRequest(
			UUID caseId,
			UUID uploadedByUserId,
			EvidenceUploaderType uploaderType,
			boolean visibleToCitizen,
			List<EvidenceFileMetadata> files) {
	}

	private final EvidenceFileJpaRepository evidenceRepository;
	private final EvidenceStorageService storageService;
	private final EvidenceUploadValidationService validationService;
	private final CaseEvidenceUploadPolicy uploadPolicy;
	private final StoredUploadService storedUploadService;

	public EvidenceUploadOrchestrator(
			EvidenceFileJpaRepository evidenceRepository,
			EvidenceStorageService storageService,
			EvidenceUploadValidationService validationService,
			CaseEvidenceUploadPolicy uploadPolicy,
			StoredUploadService storedUploadService) {
		this.evidenceRepository = evidenceRepository;
		this.storageService = storageService;
		this.validationService = validationService;
		this.uploadPolicy = uploadPolicy;
		this.storedUploadService = storedUploadService;
	}

	public List<EvidenceUploadUrl> initiateAppend(InitiateEvidenceAppendCommand command) {
		ReportCaseRow caseRow = resolveCaseForAppend(command);
		boolean visibleToCitizen = command.uploaderType() == EvidenceUploaderType.CITIZEN || command.visibleToCitizen();
		return createPendingUploads(new PendingUploadRequest(
				caseRow.id(),
				command.user().id(),
				command.uploaderType(),
				visibleToCitizen,
				command.files()));
	}

	private ReportCaseRow resolveCaseForAppend(InitiateEvidenceAppendCommand command) {
		return switch (command.uploaderType()) {
			case CITIZEN -> {
				if (command.caseCode() == null || command.caseCode().isBlank()) {
					throw Errors.badRequest(EvidenceErrors.EVIDENCE_INVALID_APPEND_COMMAND);
				}
				yield uploadPolicy.requireCitizenUploadCase(command.user(), command.caseCode());
			}
			case INTERNAL -> {
				if (command.caseId() == null) {
					throw Errors.badRequest(EvidenceErrors.EVIDENCE_INVALID_APPEND_COMMAND);
				}
				yield uploadPolicy.requireInternalUploadCase(command.user(), command.caseId());
			}
		};
	}

	public List<EvidenceUploadUrl> createPendingUploads(PendingUploadRequest request) {
		if (request.files() == null || request.files().isEmpty()) {
			return List.of();
		}

		validationService.validateFiles(request.files());

		Instant now = Instant.now();
		List<EvidenceUploadUrl> urls = new ArrayList<>();

		for (EvidenceFileMetadata file : request.files()) {
			UUID evidenceId = UUID.randomUUID();
			String friendlyEvidenceId = evidenceId.toString();
			String storageKey = storageService.buildStorageKey(request.caseId(), evidenceId, file.fileName());
			var upload = storedUploadService.prepare(
					storageKey, localUploadPath(request.uploaderType(), friendlyEvidenceId), now);

			EvidenceFileEntity entity = new EvidenceFileEntity();
			entity.setId(evidenceId);
			entity.setFriendlyEvidenceId(friendlyEvidenceId);
			entity.setCaseId(request.caseId());
			entity.setFileName(file.fileName());
			entity.setFileType(EvidenceStorageService.resolveFileType(file.mimeType()));
			entity.setMimeType(file.mimeType());
			entity.setFileSize(file.fileSize());
			entity.setStorageBucket(upload.storageBucket());
			entity.setStorageKey(upload.storageKey());
			entity.setUploadStatus(EvidenceUploadStatus.PendingUpload);
			entity.setUploadExpiresAt(upload.expiresAt());
			entity.setVisibleToCitizen(request.visibleToCitizen());
			entity.setUploadedByUserId(request.uploadedByUserId());
			entity.setUploaderType(request.uploaderType());
			entity.setCreatedAt(now);
			entity.setUpdatedAt(now);
			evidenceRepository.save(entity);

			urls.add(new EvidenceUploadUrl(friendlyEvidenceId, upload.uploadUrl()));
		}

		return urls;
	}

	private static String localUploadPath(EvidenceUploaderType uploaderType, String friendlyEvidenceId) {
		String prefix = uploaderType == EvidenceUploaderType.INTERNAL
				? "/api/internal/evidences/"
				: "/api/citizen/evidences/";
		return prefix + friendlyEvidenceId + "/content";
	}
}
