package com.crime_report.modules.anonymity.business.command;

import com.crime_report.modules.anonymity.docEntities.ReporterIdentityEntity;
import com.crime_report.modules.anonymity.docEntities.repository.ReporterIdentityJpaRepository;
import com.crime_report.modules.anonymity.service.AnonymityProperties;
import com.crime_report.modules.anonymity.service.ReporterIdentityEncryptor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

@Service
public class EncryptReporterIdentityHandler {

	private final ReporterIdentityJpaRepository repository;
	private final ReporterIdentityEncryptor encryptor;
	private final AnonymityProperties anonymityProperties;

	public EncryptReporterIdentityHandler(
			ReporterIdentityJpaRepository repository,
			ReporterIdentityEncryptor encryptor,
			AnonymityProperties anonymityProperties) {
		this.repository = repository;
		this.encryptor = encryptor;
		this.anonymityProperties = anonymityProperties;
	}

	@Transactional
	public UUID handle(EncryptReporterIdentityCommand command) {
		Objects.requireNonNull(command, "command is required");
		UUID userId = Objects.requireNonNull(command.userId(), "userId is required");
		var encryptedUserId = encryptor.encrypt(userId.toString());
		if (encryptedUserId == null) {
			throw new IllegalStateException("Reporter identity encryption returned no value");
		}

		ReporterIdentityEntity entity = new ReporterIdentityEntity();
		entity.setId(UUID.randomUUID());
		entity.setEncryptedUserId(encryptedUserId.ciphertext());
		entity.setEncryptionKeyId(encryptedUserId.keyId() != null
				? encryptedUserId.keyId()
				: anonymityProperties.getKeyId());
		entity.setCreatedAt(Instant.now());
		repository.saveAndFlush(entity);
		return entity.getId();
	}
}
