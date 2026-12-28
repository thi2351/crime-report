package com.crime_report.modules.evidence.service;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import static org.mockito.ArgumentMatchers.any;
import org.mockito.Mock;
import static org.mockito.Mockito.when;
import org.mockito.junit.jupiter.MockitoExtension;

import com.crime_report.modules.evidence.config.S3EvidenceStorageProperties;

import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.HeadObjectRequest;
import software.amazon.awssdk.services.s3.model.HeadObjectResponse;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

@ExtendWith(MockitoExtension.class)
class S3EvidenceStorageServiceTest {

	@Mock
	private S3Client s3Client;

	@Mock
	private S3Presigner presigner;

	private S3EvidenceStorageService storageService;
	private UUID caseId;
	private UUID evidenceId;

	@BeforeEach
	void setUp() {
		S3EvidenceStorageProperties properties = new S3EvidenceStorageProperties();
		properties.setRegion("ap-southeast-1");
		properties.setBucket("crime-report-evidence-test");

		storageService = new S3EvidenceStorageService(properties, s3Client, presigner);
		caseId = UUID.randomUUID();
		evidenceId = UUID.randomUUID();
	}

	@Test
	void locationLabel_returnsConfiguredBucket() {
		assertThat(storageService.locationLabel()).isEqualTo("crime-report-evidence-test");
	}

	@Test
	void objectExists_returnsTrueWhenHeadObjectSucceeds() {
		when(s3Client.headObject(any(HeadObjectRequest.class)))
				.thenReturn(HeadObjectResponse.builder().contentLength(1024L).build());

		assertThat(storageService.objectExists("cases/x/y/file.jpg")).isTrue();
	}

	@Test
	void getObjectMetadata_returnsContentLengthAndType() {
		when(s3Client.headObject(any(HeadObjectRequest.class)))
				.thenReturn(HeadObjectResponse.builder()
						.contentLength(2048L)
						.contentType("image/jpeg")
						.build());

		var metadata = storageService.getObjectMetadata("cases/x/y/file.jpg");

		assertThat(metadata).isPresent();
		assertThat(metadata.get().contentLength()).isEqualTo(2048L);
		assertThat(metadata.get().contentType()).isEqualTo("image/jpeg");
	}

	@Test
	void getObjectMetadata_returnsEmptyWhenKeyMissing() {
		when(s3Client.headObject(any(HeadObjectRequest.class)))
				.thenThrow(NoSuchKeyException.builder().message("missing").build());

		assertThat(storageService.getObjectMetadata("cases/x/y/file.jpg")).isEmpty();
	}

	@Test
	void objectExists_returnsFalseWhenKeyMissing() {
		when(s3Client.headObject(any(HeadObjectRequest.class)))
				.thenThrow(NoSuchKeyException.builder().message("missing").build());

		assertThat(storageService.objectExists("cases/x/y/file.jpg")).isFalse();
	}

	@Test
	void writeObject_isNotSupported() {
		assertThatThrownBy(() -> storageService.writeObject("key", null, 0))
				.isInstanceOf(UnsupportedOperationException.class);
	}

	@Test
	void createPresignedPutUrl_pointsAtBucketNotLocalEndpoint() {
		S3EvidenceStorageProperties properties = new S3EvidenceStorageProperties();
		properties.setBucket("crime-report-evidence-test");
		try (S3Presigner realPresigner = S3Presigner.builder()
				.region(Region.AP_SOUTHEAST_1)
				.credentialsProvider(StaticCredentialsProvider.create(AwsBasicCredentials.create("key", "secret")))
				.build()) {
			var service = new S3EvidenceStorageService(properties, s3Client, realPresigner);

			String url = service.createPresignedPutUrl(
					"cases/x/closure/result.pdf", "/api/internal/closure-attachments/1/content", 3600);

			assertThat(url)
					.startsWith("https://crime-report-evidence-test.s3.")
					.contains("/cases/x/closure/result.pdf")
					.contains("X-Amz-Signature=")
					.doesNotContain("closure-attachments");
		}
	}

	@Test
	void buildStorageKey_usesCanonicalPath() {
		String key = storageService.buildStorageKey(caseId, evidenceId, "video.mp4");
		assertThat(key).isEqualTo("cases/" + caseId + "/" + evidenceId + "_video.mp4");
	}
}
