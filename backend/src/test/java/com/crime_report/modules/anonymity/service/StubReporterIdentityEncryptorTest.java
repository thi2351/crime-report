package com.crime_report.modules.anonymity.service;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class StubReporterIdentityEncryptorTest {

	private final StubReporterIdentityEncryptor encryptor = new StubReporterIdentityEncryptor();

	@Test
	void roundTripPlaintext() {
		var encrypted = encryptor.encrypt("Nguyen Van A");
		assertThat(encrypted).isNotNull();
		assertThat(encrypted.keyId()).isEqualTo(StubReporterIdentityEncryptor.KEY_ID);

		assertThat(encryptor.decrypt(encrypted.ciphertext(), encrypted.keyId())).isEqualTo("Nguyen Van A");
	}

	@Test
	void blankValuesStayNull() {
		assertThat(encryptor.encrypt(null)).isNull();
		assertThat(encryptor.encrypt("  ")).isNull();
	}
}
