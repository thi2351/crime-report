package com.crime_report.modules.anonymity.service;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;

/**
 * Production reporter-identity encryptor: AES-256-GCM with a configured DEK.
 * Output layout is {@code [12-byte IV][ciphertext + 16-byte GCM tag]}; a fresh random IV is
 * generated per call (GCM IV reuse must never happen). Single key, no rotation (MVP).
 */
public class AesGcmReporterIdentityEncryptor implements ReporterIdentityEncryptor {

	private static final String TRANSFORMATION = "AES/GCM/NoPadding";
	private static final int IV_LENGTH = 12;
	private static final int TAG_LENGTH_BITS = 128;
	private static final int AES_256_KEY_BYTES = 32;

	private final SecretKeySpec key;
	private final String keyId;
	private final SecureRandom secureRandom = new SecureRandom();

	public AesGcmReporterIdentityEncryptor(AnonymityProperties properties) {
		if (properties.getDek() == null || properties.getDek().isBlank()) {
			throw new IllegalStateException("app.anonymity.dek must be set for AES-GCM encryption");
		}
		byte[] keyBytes;
		try {
			keyBytes = Base64.getDecoder().decode(properties.getDek().trim());
		}
		catch (IllegalArgumentException ex) {
			throw new IllegalStateException("app.anonymity.dek is not valid base64");
		}
		if (keyBytes.length != AES_256_KEY_BYTES) {
			throw new IllegalStateException(
					"app.anonymity.dek must decode to 32 bytes (AES-256); got " + keyBytes.length);
		}
		this.key = new SecretKeySpec(keyBytes, "AES");
		this.keyId = properties.getKeyId();
	}

	@Override
	public EncryptedValue encrypt(String plaintext) {
		if (plaintext == null || plaintext.isBlank()) {
			return null;
		}
		byte[] iv = new byte[IV_LENGTH];
		secureRandom.nextBytes(iv);
		try {
			Cipher cipher = Cipher.getInstance(TRANSFORMATION);
			cipher.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(TAG_LENGTH_BITS, iv));
			byte[] body = cipher.doFinal(plaintext.getBytes(StandardCharsets.UTF_8));
			byte[] combined = new byte[IV_LENGTH + body.length];
			System.arraycopy(iv, 0, combined, 0, IV_LENGTH);
			System.arraycopy(body, 0, combined, IV_LENGTH, body.length);
			return new EncryptedValue(combined, keyId);
		}
		catch (GeneralSecurityException ex) {
			throw new IllegalStateException("Reporter identity encryption failed", ex);
		}
	}

	@Override
	public String decrypt(byte[] ciphertext, String keyId) {
		if (ciphertext == null) {
			return null;
		}
		if (!this.keyId.equals(keyId)) {
			throw new IllegalArgumentException("Unsupported encryption_key_id: " + keyId);
		}
		if (ciphertext.length <= IV_LENGTH) {
			throw new IllegalArgumentException("Invalid AES-GCM ciphertext");
		}
		byte[] iv = Arrays.copyOfRange(ciphertext, 0, IV_LENGTH);
		byte[] body = Arrays.copyOfRange(ciphertext, IV_LENGTH, ciphertext.length);
		try {
			Cipher cipher = Cipher.getInstance(TRANSFORMATION);
			cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(TAG_LENGTH_BITS, iv));
			return new String(cipher.doFinal(body), StandardCharsets.UTF_8);
		}
		catch (GeneralSecurityException ex) {
			throw new IllegalArgumentException("Reporter identity decryption failed");
		}
	}
}
