package com.crime_report.shared.exception;

public final class EvidenceErrors {

	public static final ErrorItem EVIDENCE_NOT_FOUND =
			new ErrorItem("evidence", "not_found", "Evidence not found.");

	public static final ErrorItem EVIDENCE_METADATA_UNAVAILABLE =
			new ErrorItem("evidence", "unavailable", "Evidence metadata could not be loaded.");

	public static final ErrorItem CASE_CLOSED_FOR_EVIDENCE =
			new ErrorItem("reportCase", "closed", "Case is closed; evidence upload is not allowed.");

	public static final ErrorItem CASE_NOT_IN_EVIDENCE_UPLOAD_PHASE =
			new ErrorItem("reportCase", "wrong_phase", "Case is not in a phase that allows staff evidence upload.");

	public static final ErrorItem EVIDENCE_UPLOAD_NOT_ALLOWED =
			new ErrorItem("evidence", "forbidden", "You are not allowed to upload evidence for this case.");

	public static final ErrorItem EVIDENCE_UPLOAD_USER_MISMATCH =
			new ErrorItem("evidence", "forbidden", "Only the user who initiated the upload may upload this file.");

	public static final ErrorItem EVIDENCE_INVALID_APPEND_COMMAND =
			new ErrorItem("upload", "invalid_command", "Invalid evidence append command for uploader type.");

	public static final ErrorItem EVIDENCE_TOO_MANY_FILES =
			new ErrorItem("evidenceFiles", "too_many", "Too many evidence files in one request.");

	public static final ErrorItem EVIDENCE_DUPLICATE_FILE_NAME =
			new ErrorItem("fileName", "duplicate", "Duplicate file name in the same upload request.");

	public static final ErrorItem EVIDENCE_FILE_TOO_LARGE =
			new ErrorItem("fileSize", "too_large", "Evidence file exceeds the maximum allowed size.");

	public static final ErrorItem EVIDENCE_MIME_NOT_ALLOWED =
			new ErrorItem("mimeType", "not_allowed", "Evidence MIME type is not allowed.");

	public static final ErrorItem EVIDENCE_OBJECT_NOT_FOUND =
			new ErrorItem("evidence", "object_missing", "Evidence file was not found in storage.");

	public static final ErrorItem EVIDENCE_SIZE_MISMATCH =
			new ErrorItem("evidence", "size_mismatch", "Uploaded file size does not match declared size.");

	public static final ErrorItem EVIDENCE_MIME_MISMATCH =
			new ErrorItem("evidence", "mime_mismatch", "Uploaded file content type does not match declared type.");

	private EvidenceErrors() {
	}
}
