package com.crime_report.modules.evidence.config;

import com.crime_report.modules.evidence.service.EvidenceStorageService;
import com.crime_report.modules.evidence.service.LocalEvidenceStorageService;
import com.crime_report.modules.evidence.service.S3EvidenceStorageService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.auth.credentials.DefaultCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3ClientBuilder;
import software.amazon.awssdk.services.s3.S3Configuration;
import software.amazon.awssdk.services.s3.model.HeadBucketRequest;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

import java.net.URI;

@Configuration
@EnableConfigurationProperties({EvidenceStorageModeProperties.class, EvidenceUploadLimitsProperties.class})
public class EvidenceStorageConfig {

	@Configuration
	@ConditionalOnProperty(name = "app.evidence.storage.mode", havingValue = "local", matchIfMissing = true)
	@EnableConfigurationProperties(LocalEvidenceStorageProperties.class)
	static class LocalStorageConfiguration {

		@Bean
		EvidenceStorageService evidenceStorageService(LocalEvidenceStorageProperties properties) {
			return new LocalEvidenceStorageService(properties);
		}
	}

	@Configuration
	@ConditionalOnProperty(name = "app.evidence.storage.mode", havingValue = "s3")
	@EnableConfigurationProperties(S3EvidenceStorageProperties.class)
	static class S3StorageConfiguration {

		private static final Logger log = LoggerFactory.getLogger(S3StorageConfiguration.class);

		@Bean
		S3Client s3Client(S3EvidenceStorageProperties properties) {
			var builder = S3Client.builder()
					.region(Region.of(properties.getRegion()))
					.credentialsProvider(DefaultCredentialsProvider.create());
			applyS3EndpointOverride(builder, properties.getEndpointOverride());
			return builder.build();
		}

		@Bean
		S3Presigner s3Presigner(S3EvidenceStorageProperties properties) {
			var builder = S3Presigner.builder()
					.region(Region.of(properties.getRegion()))
					.credentialsProvider(DefaultCredentialsProvider.create());
			String endpointOverride = properties.getEndpointOverride();
			if (endpointOverride != null && !endpointOverride.isBlank()) {
				builder.endpointOverride(URI.create(endpointOverride));
				builder.serviceConfiguration(S3Configuration.builder()
						.pathStyleAccessEnabled(true)
						.build());
			}
			return builder.build();
		}

		@Bean
		EvidenceStorageService evidenceStorageService(
				S3EvidenceStorageProperties properties,
				S3Client s3Client,
				S3Presigner s3Presigner) {
			S3EvidenceStorageService service = new S3EvidenceStorageService(properties, s3Client, s3Presigner);
			verifyBucketReachable(s3Client, properties.getBucket());
			return service;
		}

		private static void verifyBucketReachable(S3Client s3Client, String bucket) {
			try {
				s3Client.headBucket(HeadBucketRequest.builder().bucket(bucket).build());
				log.info("Verified S3 bucket is reachable: {}", bucket);
			} catch (Exception ex) {
				throw new IllegalStateException("S3 bucket is not reachable: " + bucket, ex);
			}
		}

		private static void applyS3EndpointOverride(S3ClientBuilder builder, String endpointOverride) {
			if (endpointOverride != null && !endpointOverride.isBlank()) {
				builder.endpointOverride(URI.create(endpointOverride));
				builder.forcePathStyle(true);
			}
		}
	}
}
