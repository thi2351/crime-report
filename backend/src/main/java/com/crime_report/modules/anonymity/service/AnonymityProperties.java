package com.crime_report.modules.anonymity.service;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Encryption settings for reporter identity. Production requires {@code dek} and
 * {@code subjectLookupPepper}. The test profile may fall back to the stub encryptor
 * when no DEK bean is registered.
 */
@ConfigurationProperties(prefix = "app.anonymity")
public class AnonymityProperties {

	private String keyId = StubReporterIdentityEncryptor.KEY_ID;

	/**
	 * Base64-encoded 256-bit AES-GCM data-encryption key.
	 */
	private String dek;

	/**
	 * Secret used by {@code HmacSubjectLookupKeyDeriver} for citizen case lookup keys.
	 */
	private String subjectLookupPepper;

	public String getKeyId() {
		return keyId;
	}

	public void setKeyId(String keyId) {
		this.keyId = keyId;
	}

	public String getDek() {
		return dek;
	}

	public void setDek(String dek) {
		this.dek = dek;
	}

	public String getSubjectLookupPepper() {
		return subjectLookupPepper;
	}

	public void setSubjectLookupPepper(String subjectLookupPepper) {
		this.subjectLookupPepper = subjectLookupPepper;
	}
}
