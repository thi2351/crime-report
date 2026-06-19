package com.crime_report.modules.anonymity.service;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;

/**
 * Dev/test placeholder — NOT cryptographic security. Registered only under the {@code test}
 * profile (via {@code AnonymityConfig}); the demo/production path uses
 * {@link AesGcmReporterIdentityEncryptor}.
 */
public class StubReporterIdentityEncryptor implements ReporterIdentityEncryptor {

	static final String KEY_ID = "stub-v0";
	private static final byte[] PREFIX = "STUB:".getBytes(StandardCharsets.UTF_8);

	@Override
	public EncryptedValue encrypt(String plaintext) {
		if (plaintext == null || plaintext.isBlank()) {
			return null;
		}
		byte[] payload = plaintext.getBytes(StandardCharsets.UTF_8);
		byte[] ciphertext = Arrays.copyOf(PREFIX, PREFIX.length + payload.length);
		System.arraycopy(payload, 0, ciphertext, PREFIX.length, payload.length);
		return new EncryptedValue(ciphertext, KEY_ID);
	}

	@Override
	public String decrypt(byte[] ciphertext, String keyId) {
		if (ciphertext == null) {
			return null;
		}
		if (!KEY_ID.equals(keyId)) {
			throw new IllegalArgumentException("Unsupported encryption_key_id: " + keyId);
		}
		if (ciphertext.length < PREFIX.length || !startsWithPrefix(ciphertext)) {
			throw new IllegalArgumentException("Invalid stub ciphertext");
		}
		return new String(ciphertext, PREFIX.length, ciphertext.length - PREFIX.length, StandardCharsets.UTF_8);
	}

	private static boolean startsWithPrefix(byte[] ciphertext) {
		for (int i = 0; i < PREFIX.length; i++) {
			if (ciphertext[i] != PREFIX[i]) {
				return false;
			}
		}
		return true;
	}
}
