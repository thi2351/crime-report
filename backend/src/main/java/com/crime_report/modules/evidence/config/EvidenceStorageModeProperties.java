package com.crime_report.modules.evidence.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.evidence.storage")
public class EvidenceStorageModeProperties {

	private Mode mode = Mode.LOCAL;

	public enum Mode {
		LOCAL,
		S3
	}

	public Mode getMode() {
		return mode;
	}

	public void setMode(Mode mode) {
		this.mode = mode;
	}
}
