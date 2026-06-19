package com.crime_report.modules.anonymity.service;

import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * Dev/test placeholder — NOT production-grade pseudonymization. Replace with HMAC/KMS implementation.
 */
@Component
public class StubSubjectLookupKeyDeriver implements SubjectLookupKeyDeriver {

	static final String PREFIX = "stub-subject:";

	@Override
	public String compute(UUID userId) {
		return PREFIX + userId;
	}
}
