package com.crime_report.modules.caselocking.domain;

import java.time.Instant;
import java.util.UUID;

public record CaseLockStatus(UUID lockedByOfficerId, Instant lockedAt, Instant expiresAt) {
}
