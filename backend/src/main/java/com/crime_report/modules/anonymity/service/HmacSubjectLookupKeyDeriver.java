package com.crime_report.modules.anonymity.service;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.Base64;
import java.util.UUID;

/**
 * Production subject lookup key: HMAC-SHA256(pepper, userId) as base64url (no padding).
 */
public class HmacSubjectLookupKeyDeriver implements SubjectLookupKeyDeriver {

	private final byte[] pepperBytes;

	public HmacSubjectLookupKeyDeriver(AnonymityProperties properties) {
		String pepper = properties.getSubjectLookupPepper();
		if (pepper == null || pepper.isBlank()) {
			throw new IllegalStateException("app.anonymity.subject-lookup-pepper is required for HMAC subject lookup");
		}
		this.pepperBytes = pepper.getBytes(StandardCharsets.UTF_8);
	}

	@Override
	public String compute(UUID userId) {
		try {
			Mac mac = Mac.getInstance("HmacSHA256");
			mac.init(new SecretKeySpec(pepperBytes, "HmacSHA256"));
			byte[] digest = mac.doFinal(userId.toString().getBytes(StandardCharsets.UTF_8));
			return Base64.getUrlEncoder().withoutPadding().encodeToString(digest);
		}
		catch (GeneralSecurityException ex) {
			throw new IllegalStateException("HMAC subject lookup key computation failed", ex);
		}
	}
}
