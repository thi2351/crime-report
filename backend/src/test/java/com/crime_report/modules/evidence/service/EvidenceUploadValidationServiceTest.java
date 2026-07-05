package com.crime_report.modules.evidence.service;

import com.crime_report.shared.exception.EvidenceErrors;

import com.crime_report.modules.evidence.config.EvidenceUploadLimitsProperties;
import com.crime_report.shared.exception.Errors;
import com.crime_report.shared.exception.ValidatorException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class EvidenceUploadValidationServiceTest {

	private EvidenceUploadValidationService validationService;

	@BeforeEach
	void setUp() {
		var limits = new EvidenceUploadLimitsProperties();
		limits.setMaxFilesPerRequest(3);
		limits.setMaxFileSizeBytes(1024);
		validationService = new EvidenceUploadValidationService(limits);
	}

	@Test
	void validateFiles_acceptsAllowedMimeAndSize() {
		var files = List.of(
				new EvidenceUploadOrchestrator.EvidenceFileMetadata("a.jpg", "image/jpeg", 512),
				new EvidenceUploadOrchestrator.EvidenceFileMetadata("b.pdf", "application/pdf", 100));

		assertThatCode(() -> validationService.validateFiles(files)).doesNotThrowAnyException();
	}

	@Test
	void validateFiles_rejectsTooManyFiles() {
		var files = IntStream.range(0, 4)
				.mapToObj(i -> new EvidenceUploadOrchestrator.EvidenceFileMetadata("f" + i + ".jpg", "image/jpeg", 10))
				.toList();

		assertThatThrownBy(() -> validationService.validateFiles(files))
				.isInstanceOf(ValidatorException.class)
				.satisfies(ex -> assertThat(((ValidatorException) ex).getErrors())
						.contains(EvidenceErrors.EVIDENCE_TOO_MANY_FILES));
	}

	@Test
	void validateFiles_rejectsOversizedFile() {
		var files = List.of(
				new EvidenceUploadOrchestrator.EvidenceFileMetadata("big.jpg", "image/jpeg", 2048));

		assertThatThrownBy(() -> validationService.validateFiles(files))
				.isInstanceOf(ValidatorException.class)
				.satisfies(ex -> assertThat(((ValidatorException) ex).getErrors())
						.contains(EvidenceErrors.EVIDENCE_FILE_TOO_LARGE));
	}

	@Test
	void validateFiles_rejectsDisallowedMime() {
		var files = List.of(
				new EvidenceUploadOrchestrator.EvidenceFileMetadata("evil.exe", "application/x-msdownload", 10));

		assertThatThrownBy(() -> validationService.validateFiles(files))
				.isInstanceOf(ValidatorException.class)
				.satisfies(ex -> assertThat(((ValidatorException) ex).getErrors())
						.contains(EvidenceErrors.EVIDENCE_MIME_NOT_ALLOWED));
	}
}
