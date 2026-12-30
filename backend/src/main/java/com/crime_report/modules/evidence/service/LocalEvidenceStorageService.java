package com.crime_report.modules.evidence.service;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import com.crime_report.modules.evidence.config.LocalEvidenceStorageProperties;

public class LocalEvidenceStorageService implements EvidenceStorageService {

	private static final Logger log = LoggerFactory.getLogger(LocalEvidenceStorageService.class);

	private static final String CONTENT_TYPE_SIDECAR_SUFFIX = ".content-type";

	private static final Map<String, String> EXTENSION_CONTENT_TYPES = Map.ofEntries(
			Map.entry("jpg", "image/jpeg"),
			Map.entry("jpeg", "image/jpeg"),
			Map.entry("png", "image/png"),
			Map.entry("gif", "image/gif"),
			Map.entry("webp", "image/webp"),
			Map.entry("pdf", "application/pdf"),
			Map.entry("mp4", "video/mp4"),
			Map.entry("webm", "video/webm"),
			Map.entry("mp3", "audio/mpeg"),
			Map.entry("wav", "audio/wav"),
			Map.entry("ogg", "audio/ogg"));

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
	public String createPresignedPutUrl(String storageKey, String localUploadPath, int expirySeconds) {
		return publicBaseUrl + localUploadPath;
	}

	@Override
	public Optional<StoredObjectMetadata> getObjectMetadata(String storageKey) {
		Path target = resolveObjectPath(storageKey);
		if (!Files.exists(target)) {
			return Optional.empty();
		}
		try {
			return Optional.of(new StoredObjectMetadata(Files.size(target), resolveContentType(target)));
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
			return Optional.of(new StoredObjectContent(
					Files.newInputStream(target),
					Files.size(target),
					resolveContentType(target)));
		} catch (IOException ex) {
			throw new IllegalStateException("Failed to open local evidence file", ex);
		}
	}

	@Override
	public void writeObject(String storageKey, InputStream inputStream, long contentLength) {
		Path target = resolveObjectPath(storageKey);
		try {
			Files.createDirectories(target.getParent());
			Files.copy(inputStream, target, StandardCopyOption.REPLACE_EXISTING);
			persistContentType(target);
			log.debug("Wrote evidence object to {}", target);
		} catch (IOException ex) {
			throw new IllegalStateException("Failed to write evidence file to local storage", ex);
		}
	}

	@Override
	public void deleteObject(String storageKey) {
		try {
			Path target = resolveObjectPath(storageKey);
			Files.deleteIfExists(target);
			Files.deleteIfExists(contentTypeSidecar(target));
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

	private void persistContentType(Path target) throws IOException {
		String contentType = firstNonBlank(
				currentRequestContentType(),
				probeContentType(target),
				contentTypeFromExtension(target));
		Path sidecar = contentTypeSidecar(target);
		if (hasText(contentType)) {
			Files.writeString(sidecar, normalizeContentType(contentType), StandardCharsets.UTF_8);
		} else {
			Files.deleteIfExists(sidecar);
		}
	}

	private String resolveContentType(Path target) throws IOException {
		String sidecar = readContentTypeSidecar(target);
		if (hasText(sidecar)) {
			return sidecar;
		}
		return firstNonBlank(probeContentType(target), contentTypeFromExtension(target));
	}

	private static String readContentTypeSidecar(Path target) throws IOException {
		Path sidecar = contentTypeSidecar(target);
		if (!Files.exists(sidecar)) {
			return null;
		}
		String value = Files.readString(sidecar, StandardCharsets.UTF_8);
		return hasText(value) ? normalizeContentType(value) : null;
	}

	private static Path contentTypeSidecar(Path target) {
		return target.resolveSibling(target.getFileName() + CONTENT_TYPE_SIDECAR_SUFFIX);
	}

	private static String currentRequestContentType() {
		RequestAttributes attributes = RequestContextHolder.getRequestAttributes();
		if (attributes instanceof ServletRequestAttributes servletAttributes) {
			return servletAttributes.getRequest().getContentType();
		}
		return null;
	}

	private static String probeContentType(Path target) throws IOException {
		return Files.probeContentType(target);
	}

	private static String contentTypeFromExtension(Path target) {
		String fileName = target.getFileName().toString();
		int dot = fileName.lastIndexOf('.');
		if (dot < 0 || dot == fileName.length() - 1) {
			return null;
		}
		return EXTENSION_CONTENT_TYPES.get(fileName.substring(dot + 1).toLowerCase(Locale.ROOT));
	}

	private static String normalizeContentType(String contentType) {
		int semicolon = contentType.indexOf(';');
		String type = semicolon >= 0 ? contentType.substring(0, semicolon) : contentType;
		return type.trim().toLowerCase(Locale.ROOT);
	}

	private static String firstNonBlank(String... values) {
		for (String value : values) {
			if (hasText(value)) {
				return value;
			}
		}
		return null;
	}

	private static boolean hasText(String value) {
		return value != null && !value.isBlank();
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
