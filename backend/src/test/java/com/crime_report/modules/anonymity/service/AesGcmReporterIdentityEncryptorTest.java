package com.crime_report.modules.anonymity.service;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AesGcmReporterIdentityEncryptorTest {

	private static final String DEK = "WdQx2JytnIEFvRAkeCgIr1GwYiVqiI4BCukliA+LyvM=";
	private static final String KEY_ID = "dek-v1";

	private final AesGcmReporterIdentityEncryptor encryptor = newEncryptor(DEK, KEY_ID);

	private static AesGcmReporterIdentityEncryptor newEncryptor(String dek, String keyId) {
		AnonymityProperties props = new AnonymityProperties();
		props.setDek(dek);
		props.setKeyId(keyId);
		return new AesGcmReporterIdentityEncryptor(props);
	}

	@Test
	void roundTripReturnsOriginalIncludingVietnameseDiacritics() {
		var encrypted = encryptor.encrypt("Nguyễn Văn Á — 0900111222");
		assertThat(encrypted).isNotNull();
		assertThat(encrypted.keyId()).isEqualTo(KEY_ID);
		assertThat(encryptor.decrypt(encrypted.ciphertext(), encrypted.keyId()))
				.isEqualTo("Nguyễn Văn Á — 0900111222");
	}

	@Test
	void sameInputProducesDifferentCiphertextDueToRandomIv() {
		var first = encryptor.encrypt("Nguyễn Test");
		var second = encryptor.encrypt("Nguyễn Test");
		assertThat(first.ciphertext()).isNotEqualTo(second.ciphertext());
		assertThat(encryptor.decrypt(first.ciphertext(), KEY_ID))
				.isEqualTo(encryptor.decrypt(second.ciphertext(), KEY_ID))
				.isEqualTo("Nguyễn Test");
	}

	@Test
	void ciphertextIsNeitherPlaintextNorStubPrefixed() {
		String plaintext = "0900111222";
		var encrypted = encryptor.encrypt(plaintext);
		assertThat(new String(encrypted.ciphertext())).doesNotContain(plaintext);
		assertThat(new String(encrypted.ciphertext())).doesNotStartWith("STUB:");
		assertThat(encrypted.ciphertext().length).isGreaterThan(plaintext.length());
	}

	@Test
	void blankValuesStayNull() {
		assertThat(encryptor.encrypt(null)).isNull();
		assertThat(encryptor.encrypt("  ")).isNull();
		assertThat(encryptor.decrypt(null, KEY_ID)).isNull();
	}

	@Test
	void decryptWithWrongKeyIdThrows() {
		var encrypted = encryptor.encrypt("secret");
		assertThatThrownBy(() -> encryptor.decrypt(encrypted.ciphertext(), "stub-v0"))
				.isInstanceOf(IllegalArgumentException.class)
				.hasMessageContaining("encryption_key_id");
	}

	@Test
	void tamperedCiphertextFailsAuthentication() {
		var encrypted = encryptor.encrypt("secret");
		byte[] tampered = encrypted.ciphertext().clone();
		tampered[tampered.length - 1] ^= 0x01;
		assertThatThrownBy(() -> encryptor.decrypt(tampered, KEY_ID))
				.isInstanceOf(IllegalArgumentException.class)
				.hasMessageContaining("decryption failed");
	}

	@Test
	void truncatedCiphertextIsRejected() {
		assertThatThrownBy(() -> encryptor.decrypt(new byte[] {1, 2, 3}, KEY_ID))
				.isInstanceOf(IllegalArgumentException.class);
	}

	@Test
	void wrongLengthDekFailsFast() {
		String sixteenByteKey = "AAAAAAAAAAAAAAAAAAAAAA==";
		assertThatThrownBy(() -> newEncryptor(sixteenByteKey, KEY_ID))
				.isInstanceOf(IllegalStateException.class)
				.hasMessageContaining("32 bytes");
	}

	@Test
	void missingDekFailsFast() {
		assertThatThrownBy(() -> newEncryptor("  ", KEY_ID))
				.isInstanceOf(IllegalStateException.class)
				.hasMessageContaining("dek");
	}

	@Test
	void nonBase64DekFailsFast() {
		assertThatThrownBy(() -> newEncryptor("not valid base64!!!", KEY_ID))
				.isInstanceOf(IllegalStateException.class);
	}
}
