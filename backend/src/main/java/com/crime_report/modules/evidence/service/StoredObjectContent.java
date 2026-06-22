package com.crime_report.modules.evidence.service;

import java.io.InputStream;

/** Open storage object — caller must close {@link #inputStream()}. */
public record StoredObjectContent(
		InputStream inputStream,
		long contentLength,
		String contentType) {
}
