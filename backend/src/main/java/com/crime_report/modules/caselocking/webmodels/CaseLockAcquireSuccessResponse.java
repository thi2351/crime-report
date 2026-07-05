package com.crime_report.modules.caselocking.webmodels;

import java.util.UUID;

public record CaseLockAcquireSuccessResponse(boolean acquired, String lockToken, UUID lockedByOfficerId) {
}
