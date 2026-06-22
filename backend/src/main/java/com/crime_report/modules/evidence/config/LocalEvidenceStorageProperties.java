package com.crime_report.modules.evidence.config;

import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "app.evidence.storage.local")
public class LocalEvidenceStorageProperties {

	@NotBlank
	private String basePath = "storage/evidence";

	/** Empty = return app-relative PUT path (e.g. /api/citizen/evidences/{id}/content). */
	private String publicBaseUrl = "";

	@NotBlank
	private String locationLabel = "local";

	public String getBasePath() {
		return basePath;
	}

	public void setBasePath(String basePath) {
		this.basePath = basePath;
	}

	public String getPublicBaseUrl() {
		return publicBaseUrl;
	}

	public void setPublicBaseUrl(String publicBaseUrl) {
		this.publicBaseUrl = publicBaseUrl;
	}

	public String getLocationLabel() {
		return locationLabel;
	}

	public void setLocationLabel(String locationLabel) {
		this.locationLabel = locationLabel;
	}
}
