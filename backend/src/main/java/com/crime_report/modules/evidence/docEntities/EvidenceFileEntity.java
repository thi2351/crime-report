package com.crime_report.modules.evidence.docEntities;

import com.crime_report.modules.evidence.domain.EvidenceUploaderType;
import com.crime_report.modules.evidence.domain.EvidenceUploadStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "evidence_files")
public class EvidenceFileEntity {

	@Id
	private UUID id;

	@Column(name = "friendly_evidence_id", nullable = false, unique = true)
	private String friendlyEvidenceId;

	@Column(name = "case_id", nullable = false)
	private UUID caseId;

	@Column(name = "file_name", nullable = false)
	private String fileName;

	@Column(name = "file_type", nullable = false)
	private String fileType;

	@Column(name = "mime_type", nullable = false)
	private String mimeType;

	@Column(name = "file_size", nullable = false)
	private long fileSize;

	@Column(name = "storage_bucket", nullable = false)
	private String storageBucket;

	@Column(name = "storage_key", nullable = false)
	private String storageKey;

	private String checksum;

	@Enumerated(EnumType.STRING)
	@Column(name = "upload_status", nullable = false)
	private EvidenceUploadStatus uploadStatus;

	@Column(name = "upload_expires_at")
	private Instant uploadExpiresAt;

	@Column(name = "confirmed_at")
	private Instant confirmedAt;

	@Column(name = "last_reconciled_at")
	private Instant lastReconciledAt;

	@Column(name = "uploaded_at")
	private Instant uploadedAt;

	@Column(name = "created_at", nullable = false)
	private Instant createdAt;

	@Column(name = "updated_at", nullable = false)
	private Instant updatedAt;

	@Column(name = "visible_to_citizen", nullable = false)
	private boolean visibleToCitizen = true;

	@Column(name = "uploaded_by_user_id")
	private UUID uploadedByUserId;

	@Enumerated(EnumType.STRING)
	@Column(name = "uploader_type", nullable = false)
	private EvidenceUploaderType uploaderType = EvidenceUploaderType.CITIZEN;

	public UUID getId() {
		return id;
	}

	public void setId(UUID id) {
		this.id = id;
	}

	public String getFriendlyEvidenceId() {
		return friendlyEvidenceId;
	}

	public void setFriendlyEvidenceId(String friendlyEvidenceId) {
		this.friendlyEvidenceId = friendlyEvidenceId;
	}

	public UUID getCaseId() {
		return caseId;
	}

	public void setCaseId(UUID caseId) {
		this.caseId = caseId;
	}

	public String getFileName() {
		return fileName;
	}

	public void setFileName(String fileName) {
		this.fileName = fileName;
	}

	public String getFileType() {
		return fileType;
	}

	public void setFileType(String fileType) {
		this.fileType = fileType;
	}

	public String getMimeType() {
		return mimeType;
	}

	public void setMimeType(String mimeType) {
		this.mimeType = mimeType;
	}

	public long getFileSize() {
		return fileSize;
	}

	public void setFileSize(long fileSize) {
		this.fileSize = fileSize;
	}

	public String getStorageBucket() {
		return storageBucket;
	}

	public void setStorageBucket(String storageBucket) {
		this.storageBucket = storageBucket;
	}

	public String getStorageKey() {
		return storageKey;
	}

	public void setStorageKey(String storageKey) {
		this.storageKey = storageKey;
	}

	public String getChecksum() {
		return checksum;
	}

	public void setChecksum(String checksum) {
		this.checksum = checksum;
	}

	public EvidenceUploadStatus getUploadStatus() {
		return uploadStatus;
	}

	public void setUploadStatus(EvidenceUploadStatus uploadStatus) {
		this.uploadStatus = uploadStatus;
	}

	public Instant getUploadExpiresAt() {
		return uploadExpiresAt;
	}

	public void setUploadExpiresAt(Instant uploadExpiresAt) {
		this.uploadExpiresAt = uploadExpiresAt;
	}

	public Instant getConfirmedAt() {
		return confirmedAt;
	}

	public void setConfirmedAt(Instant confirmedAt) {
		this.confirmedAt = confirmedAt;
	}

	public Instant getLastReconciledAt() {
		return lastReconciledAt;
	}

	public void setLastReconciledAt(Instant lastReconciledAt) {
		this.lastReconciledAt = lastReconciledAt;
	}

	public Instant getUploadedAt() {
		return uploadedAt;
	}

	public void setUploadedAt(Instant uploadedAt) {
		this.uploadedAt = uploadedAt;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public void setCreatedAt(Instant createdAt) {
		this.createdAt = createdAt;
	}

	public Instant getUpdatedAt() {
		return updatedAt;
	}

	public void setUpdatedAt(Instant updatedAt) {
		this.updatedAt = updatedAt;
	}

	public boolean isVisibleToCitizen() {
		return visibleToCitizen;
	}

	public void setVisibleToCitizen(boolean visibleToCitizen) {
		this.visibleToCitizen = visibleToCitizen;
	}

	public UUID getUploadedByUserId() {
		return uploadedByUserId;
	}

	public void setUploadedByUserId(UUID uploadedByUserId) {
		this.uploadedByUserId = uploadedByUserId;
	}

	public EvidenceUploaderType getUploaderType() {
		return uploaderType;
	}

	public void setUploaderType(EvidenceUploaderType uploaderType) {
		this.uploaderType = uploaderType;
	}
}
