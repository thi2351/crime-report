package com.crime_report.modules.anonymity.docEntities;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "reporter_identities")
public class ReporterIdentityEntity {

	@Id
	private java.util.UUID id;

	@Column(name = "encrypted_user_id", nullable = false)
	private byte[] encryptedUserId;

	@Column(name = "encryption_key_id", nullable = false)
	private String encryptionKeyId;

	@Column(name = "created_at", nullable = false)
	private Instant createdAt;

	public java.util.UUID getId() {
		return id;
	}

	public void setId(java.util.UUID id) {
		this.id = id;
	}

	public byte[] getEncryptedUserId() {
		return encryptedUserId;
	}

	public void setEncryptedUserId(byte[] encryptedUserId) {
		this.encryptedUserId = encryptedUserId;
	}

	public String getEncryptionKeyId() {
		return encryptionKeyId;
	}

	public void setEncryptionKeyId(String encryptionKeyId) {
		this.encryptionKeyId = encryptionKeyId;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public void setCreatedAt(Instant createdAt) {
		this.createdAt = createdAt;
	}
}
