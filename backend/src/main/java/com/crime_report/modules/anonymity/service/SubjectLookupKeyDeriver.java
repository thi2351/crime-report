package com.crime_report.modules.anonymity.service;

import java.util.UUID;

/**
 * Derives opaque {@code subject_lookup_key} for {@code citizen_case_links} from JWT subject (user id).
 * Production target: HMAC-SHA256 with pepper/KMS — not stored on {@code report_cases}.
 */
public interface SubjectLookupKeyDeriver {

	String compute(UUID userId);
}
