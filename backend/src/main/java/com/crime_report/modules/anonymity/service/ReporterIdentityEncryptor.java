package com.crime_report.modules.anonymity.service;

/**
 * Encrypts reporter PII before persistence. Production target: AES-256-GCM with DEK/KMS
 * ({@code encryption_key_id} on {@code reporter_identities}).
 */
public interface ReporterIdentityEncryptor {

	EncryptedValue encrypt(String plaintext);

	String decrypt(byte[] ciphertext, String keyId);

	record EncryptedValue(byte[] ciphertext, String keyId) {
	}
}
