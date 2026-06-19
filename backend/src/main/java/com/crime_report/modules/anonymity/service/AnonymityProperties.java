package com.crime_report.modules.anonymity.service;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Reserved for real encryption: {@code dek} (base64 AES-256 key), {@code keyId} (e.g. dek-v1).
 */
@ConfigurationProperties(prefix = "app.anonymity")
public class AnonymityProperties {

	private String keyId = StubReporterIdentityEncryptor.KEY_ID;

	/**
	 * Base64-encoded 256-bit DEK — unused by stub; required when AES-GCM is implemented.
	 */
	private String dek;

	/**
	 * Reserved for {@code HmacSubjectLookupKeyDeriver} — unused by stub.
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
