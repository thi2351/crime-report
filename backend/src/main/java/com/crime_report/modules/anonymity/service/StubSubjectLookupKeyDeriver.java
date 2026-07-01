package com.crime_report.modules.anonymity.service;

import java.util.UUID;

/**
 * Dev/test placeholder — NOT production-grade pseudonymization. Replace with HMAC/KMS implementation.
 */
public class StubSubjectLookupKeyDeriver implements SubjectLookupKeyDeriver {

	static final String PREFIX = "stub-subject:";

	public static String legacyKey(UUID userId) {
		return PREFIX + userId;
	}

	@Override
	public String compute(UUID userId) {
		return legacyKey(userId);
	}
}
