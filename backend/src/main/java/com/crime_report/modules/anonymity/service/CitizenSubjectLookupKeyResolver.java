package com.crime_report.modules.anonymity.service;

import org.springframework.stereotype.Component;

import java.util.List;
import java.util.UUID;

/**
 * Resolves all lookup keys for a citizen — primary (HMAC or stub) plus legacy stub rows for dual-read.
 */
@Component
public class CitizenSubjectLookupKeyResolver {

	private final SubjectLookupKeyDeriver subjectLookupKeyDeriver;

	public CitizenSubjectLookupKeyResolver(SubjectLookupKeyDeriver subjectLookupKeyDeriver) {
		this.subjectLookupKeyDeriver = subjectLookupKeyDeriver;
	}

	public List<String> resolveAll(UUID userId) {
		String primary = subjectLookupKeyDeriver.compute(userId);
		String legacy = StubSubjectLookupKeyDeriver.legacyKey(userId);
		if (primary.equals(legacy)) {
			return List.of(primary);
		}
		return List.of(primary, legacy);
	}

	public static String primaryOnly(SubjectLookupKeyDeriver deriver, UUID userId) {
		return deriver.compute(userId);
	}
}
