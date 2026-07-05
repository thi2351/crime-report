package com.crime_report.modules.evidence.service;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.crime_report.modules.evidence.config.LocalEvidenceStorageProperties;
import com.crime_report.modules.evidence.domain.EvidenceUploaderType;

public class LocalEvidenceStorageService implements EvidenceStorageService {

	private static final Logger log = LoggerFactory.getLogger(LocalEvidenceStorageService.class);

	private final Path basePath;
	private final String publicBaseUrl;
	private final String locationLabel;

	public LocalEvidenceStorageService(LocalEvidenceStorageProperties properties) {
		this.basePath = resolveBasePath(properties.getBasePath());
		this.publicBaseUrl = stripTrailingSlash(properties.getPublicBaseUrl());
		this.locationLabel = properties.getLocationLabel();
		ensureBaseDirectory();
	}

	@Override
	public String locationLabel() {
		return locationLabel;
	}

	@Override
	public String createPresignedPutUrl(
			String storageKey,
			String friendlyEvidenceId,
			int expirySeconds,
			EvidenceUploaderType uploaderType) {
		String pathPrefix = uploaderType == EvidenceUploaderType.INTERNAL
				? "/api/internal/evidences/"
				: "/api/citizen/evidences/";
		String path = pathPrefix + friendlyEvidenceId + "/content";
		if (publicBaseUrl == null || publicBaseUrl.isBlank()) {
			return path;
		}
		return publicBaseUrl + path;
	}

	@Override
	public Optional<StoredObjectMetadata> getObjectMetadata(String storageKey) {
		Path target = resolveObjectPath(storageKey);
		if (!Files.exists(target)) {
			return Optional.empty();
		}
		try {
			return Optional.of(new StoredObjectMetadata(Files.size(target), null));
		} catch (IOException ex) {
			throw new IllegalStateException("Failed to read local evidence file metadata", ex);
		}
	}

	@Override
	public Optional<StoredObjectContent> openObject(String storageKey) {
		Path target = resolveObjectPath(storageKey);
		if (!Files.exists(target)) {
			return Optional.empty();
		}
		try {
			String contentType = Files.probeContentType(target);
			return Optional.of(new StoredObjectContent(
					Files.newInputStream(target),
					Files.size(target),
					contentType));
		} catch (IOException ex) {
			throw new IllegalStateException("Failed to open local evidence file", ex);
		}
	}

	@Override
	public void writeObject(String storageKey, InputStream inputStream, long contentLength) {
		Path target = resolveObjectPath(storageKey);
		try {
			Files.createDirectories(target.getParent());
			Files.copy(inputStream, target);
			log.debug("Wrote evidence object to {}", target);
		} catch (IOException ex) {
			throw new IllegalStateException("Failed to write evidence file to local storage", ex);
		}
	}

	@Override
	public void deleteObject(String storageKey) {
		try {
			Files.deleteIfExists(resolveObjectPath(storageKey));
		} catch (IOException ex) {
			throw new IllegalStateException("Failed to delete evidence file from local storage", ex);
		}
	}

	Path resolveObjectPath(String storageKey) {
		Path target = basePath.resolve(storageKey.replace('/', java.io.File.separatorChar)).normalize();
		if (!target.startsWith(basePath)) {
			throw new IllegalArgumentException("Storage key escapes evidence base path: " + storageKey);
		}
		return target;
	}

	private void ensureBaseDirectory() {
		try {
			Files.createDirectories(basePath);
		} catch (IOException ex) {
			throw new IllegalStateException("Failed to create local evidence storage directory: " + basePath, ex);
		}
	}

	private static Path resolveBasePath(String configuredPath) {
		Path path = Path.of(configuredPath);
		if (!path.isAbsolute()) {
			path = Path.of(System.getProperty("user.dir")).resolve(path).normalize();
		}
		return path;
	}

	private static String stripTrailingSlash(String url) {
		if (url == null || url.isBlank()) {
			return "";
		}
		return url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
	}
}
