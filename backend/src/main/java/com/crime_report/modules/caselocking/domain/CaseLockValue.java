package com.crime_report.modules.caselocking.domain;

import java.time.Instant;
import java.util.UUID;

public record CaseLockValue(UUID officerId, String lockToken, Instant lockedAt) {
}
