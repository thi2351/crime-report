package com.crime_report.modules.caselocking.webmodels;

import java.util.UUID;

public record LockTokenRequest(UUID officerId, String lockToken) {
}
