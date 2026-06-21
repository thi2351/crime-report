package com.crime_report.modules.evidence.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.util.List;

@Validated
@ConfigurationProperties(prefix = "app.evidence")
public class EvidenceUploadLimitsProperties {

	private int maxFilesPerRequest = 10;

	private long maxFileSizeBytes = 104_857_600L;

	private List<String> allowedMimePrefixes = List.of(
			"image/",
			"video/",
			"audio/",
			"application/pdf");

	public int getMaxFilesPerRequest() {
		return maxFilesPerRequest;
	}

	public void setMaxFilesPerRequest(int maxFilesPerRequest) {
		this.maxFilesPerRequest = maxFilesPerRequest;
	}

	public long getMaxFileSizeBytes() {
		return maxFileSizeBytes;
	}

	public void setMaxFileSizeBytes(long maxFileSizeBytes) {
		this.maxFileSizeBytes = maxFileSizeBytes;
	}

	public List<String> getAllowedMimePrefixes() {
		return allowedMimePrefixes;
	}

	public void setAllowedMimePrefixes(List<String> allowedMimePrefixes) {
		this.allowedMimePrefixes = allowedMimePrefixes;
	}
}
