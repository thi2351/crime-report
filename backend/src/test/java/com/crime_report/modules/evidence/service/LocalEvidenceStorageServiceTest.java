package com.crime_report.modules.evidence.service;

import com.crime_report.modules.evidence.config.LocalEvidenceStorageProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class LocalEvidenceStorageServiceTest {

	@TempDir
	Path tempDir;

	private LocalEvidenceStorageService storageService;
	private UUID caseId;
	private UUID evidenceId;
	private String friendlyEvidenceId;

	@BeforeEach
	void setUp() {
		LocalEvidenceStorageProperties properties = new LocalEvidenceStorageProperties();
		properties.setBasePath(tempDir.toString());
		properties.setPublicBaseUrl("http://localhost:8080");
		properties.setLocationLabel("local");

		storageService = new LocalEvidenceStorageService(properties);
		caseId = UUID.randomUUID();
		evidenceId = UUID.randomUUID();
		friendlyEvidenceId = "photo.jpg";
	}

	@Test
	void buildStorageKey_usesCanonicalPath() {
		String key = storageService.buildStorageKey(caseId, evidenceId, "photo.jpg");
		assertThat(key).isEqualTo("cases/" + caseId + "/" + evidenceId + "_photo.jpg");
	}

	@Test
	void writeObject_persistsFile_andObjectExistsReturnsTrue() throws Exception {
		String storageKey = storageService.buildStorageKey(caseId, evidenceId, "photo.jpg");
		byte[] content = "image-bytes".getBytes(StandardCharsets.UTF_8);

		storageService.writeObject(storageKey, new ByteArrayInputStream(content), content.length);

		assertThat(storageService.objectExists(storageKey)).isTrue();
		Path file = storageService.resolveObjectPath(storageKey);
		assertThat(Files.readAllBytes(file)).isEqualTo(content);
	}

	@Test
	void getObjectMetadata_returnsFileSizeAndProbedContentType() throws Exception {
		String storageKey = storageService.buildStorageKey(caseId, evidenceId, "photo.jpg");
		byte[] content = "image-bytes".getBytes(StandardCharsets.UTF_8);
		storageService.writeObject(storageKey, new ByteArrayInputStream(content), content.length);

		var metadata = storageService.getObjectMetadata(storageKey);

		assertThat(metadata).isPresent();
		assertThat(metadata.get().contentLength()).isEqualTo(content.length);
		assertThat(metadata.get().contentType()).isEqualTo("image/jpeg");
	}

	@Test
	void writeObject_replacesExistingFileOnRetry() throws Exception {
		String storageKey = storageService.buildStorageKey(caseId, evidenceId, "photo.jpg");
		byte[] first = "first-bytes".getBytes(StandardCharsets.UTF_8);
		byte[] second = "retry-bytes".getBytes(StandardCharsets.UTF_8);

		storageService.writeObject(storageKey, new ByteArrayInputStream(first), first.length);
		storageService.writeObject(storageKey, new ByteArrayInputStream(second), second.length);

		Path file = storageService.resolveObjectPath(storageKey);
		assertThat(Files.readAllBytes(file)).isEqualTo(second);
		assertThat(storageService.getObjectMetadata(storageKey).orElseThrow().contentLength())
				.isEqualTo(second.length);
	}

	@Test
	void openObject_returnsStreamWhenFileExists() throws Exception {
		String storageKey = storageService.buildStorageKey(caseId, evidenceId, "photo.jpg");
		byte[] content = "image-bytes".getBytes(StandardCharsets.UTF_8);
		storageService.writeObject(storageKey, new ByteArrayInputStream(content), content.length);

		var opened = storageService.openObject(storageKey);

		assertThat(opened).isPresent();
		try (var in = opened.get().inputStream()) {
			assertThat(in.readAllBytes()).isEqualTo(content);
		}
		assertThat(opened.get().contentLength()).isEqualTo(content.length);
	}

	@Test
	void openObject_returnsEmptyWhenFileMissing() {
		String storageKey = storageService.buildStorageKey(caseId, evidenceId, "missing.jpg");

		assertThat(storageService.openObject(storageKey)).isEmpty();
	}

	@Test
	void getObjectMetadata_returnsEmptyWhenFileMissing() {
		String storageKey = storageService.buildStorageKey(caseId, evidenceId, "missing.jpg");

		assertThat(storageService.getObjectMetadata(storageKey)).isEmpty();
	}

	@Test
	void createPresignedPutUrl_returnsRelativeCitizenPathWhenPublicBaseUrlBlank() {
		LocalEvidenceStorageProperties relative = new LocalEvidenceStorageProperties();
		relative.setBasePath(tempDir.toString());
		relative.setPublicBaseUrl("");
		var relativeService = new LocalEvidenceStorageService(relative);

		String storageKey = relativeService.buildStorageKey(caseId, evidenceId, "photo.jpg");
		String url = relativeService.createPresignedPutUrl(
				storageKey, "/api/citizen/evidences/" + friendlyEvidenceId + "/content", 3600);

		assertThat(url).isEqualTo("/api/citizen/evidences/" + friendlyEvidenceId + "/content");
	}

	@Test
	void createPresignedPutUrl_returnsAuthenticatedCitizenPath() {
		String storageKey = storageService.buildStorageKey(caseId, evidenceId, "photo.jpg");

		String url = storageService.createPresignedPutUrl(
				storageKey, "/api/citizen/evidences/" + friendlyEvidenceId + "/content", 3600);

		assertThat(url).isEqualTo("http://localhost:8080/api/citizen/evidences/" + friendlyEvidenceId + "/content");
	}

	@Test
	void createPresignedPutUrl_returnsAuthenticatedInternalPath() {
		String storageKey = storageService.buildStorageKey(caseId, evidenceId, "photo.jpg");

		String url = storageService.createPresignedPutUrl(
				storageKey, "/api/internal/evidences/" + friendlyEvidenceId + "/content", 3600);

		assertThat(url).isEqualTo("http://localhost:8080/api/internal/evidences/" + friendlyEvidenceId + "/content");
	}

	@Test
	void resolveObjectPath_rejectsPathTraversal() {
		assertThatThrownBy(() -> storageService.resolveObjectPath("../../../escape.txt"))
				.isInstanceOf(IllegalArgumentException.class)
				.hasMessageContaining("escapes evidence base path");
	}

	@Test
	void deleteObject_removesFile() throws Exception {
		String storageKey = storageService.buildStorageKey(caseId, evidenceId, "photo.jpg");
		storageService.writeObject(storageKey, new ByteArrayInputStream(new byte[] {1}), 1);

		storageService.deleteObject(storageKey);

		assertThat(storageService.objectExists(storageKey)).isFalse();
	}
}
