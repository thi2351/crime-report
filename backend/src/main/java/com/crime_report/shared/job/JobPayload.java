package com.crime_report.shared.job;

public record JobPayload(JobType type, String referenceId, String payloadJson) {
}
