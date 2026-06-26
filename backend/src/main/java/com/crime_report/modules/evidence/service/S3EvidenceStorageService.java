package com.crime_report.modules.evidence.service;

import java.io.InputStream;
import java.time.Duration;
import java.util.Optional;
import java.util.UUID;

import com.crime_report.modules.evidence.config.S3EvidenceStorageProperties;
import com.crime_report.modules.evidence.domain.EvidenceUploaderType;

import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.HeadObjectRequest;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.PresignedPutObjectRequest;

public class S3EvidenceStorageService implements EvidenceStorageService {

	private final String bucket;
	private final S3Client s3Client;
	private final S3Presigner presigner;

	public S3EvidenceStorageService(
			S3EvidenceStorageProperties properties,
			S3Client s3Client,
			S3Presigner presigner) {
		this.bucket = properties.getBucket();
		this.s3Client = s3Client;
		this.presigner = presigner;
	}

	@Override
	public String locationLabel() {
		return bucket;
	}

	@Override
	public String buildStorageKey(UUID caseId, UUID evidenceId, String fileName) {
		return "cases/" + caseId + "/" + evidenceId + "/" + fileName;
	}

	@Override
	public String createPresignedPutUrl(String storageKey, int expirySeconds, EvidenceUploaderType uploaderType) {
		return createPresignedPutUrl(storageKey, expirySeconds);
	}

	@Override
	public String createPresignedPutUrl(String storageKey, int expirySeconds) {
		try {
			PutObjectRequest putRequest = PutObjectRequest.builder()
					.bucket(bucket)
					.key(storageKey)
					.build();
			PresignedPutObjectRequest presigned = presigner.presignPutObject(builder -> builder
					.putObjectRequest(putRequest)
					.signatureDuration(Duration.ofSeconds(expirySeconds)));
			return presigned.url().toString();
		} catch (SdkException ex) {
			throw new IllegalStateException("Failed to create presigned upload URL", ex);
		}
	}

	@Override
	public Optional<StoredObjectMetadata> getObjectMetadata(String storageKey) {
		try {
			var response = s3Client.headObject(HeadObjectRequest.builder()
					.bucket(bucket)
					.key(storageKey)
					.build());
			return Optional.of(new StoredObjectMetadata(
					response.contentLength(),
					response.contentType()));
		} catch (NoSuchKeyException ex) {
			return Optional.empty();
		} catch (SdkException ex) {
			throw new IllegalStateException("Failed to read S3 object metadata", ex);
		}
	}

	@Override
	public Optional<StoredObjectContent> openObject(String storageKey) {
		try {
			var response = s3Client.getObject(GetObjectRequest.builder()
					.bucket(bucket)
					.key(storageKey)
					.build());
			Long length = response.response().contentLength();
			return Optional.of(new StoredObjectContent(
					response,
					length != null ? length : -1L,
					response.response().contentType()));
		} catch (NoSuchKeyException ex) {
			return Optional.empty();
		} catch (SdkException ex) {
			throw new IllegalStateException("Failed to open S3 object", ex);
		}
	}

	@Override
	public void writeObject(String storageKey, InputStream inputStream, long contentLength) {
		throw new UnsupportedOperationException("Direct writes are not supported in S3 mode; use presigned PUT URLs");
	}

	@Override
	public void deleteObject(String storageKey) {
		try {
			s3Client.deleteObject(builder -> builder.bucket(bucket).key(storageKey));
		} catch (SdkException ex) {
			throw new IllegalStateException("Failed to delete S3 object", ex);
		}
	}
}
