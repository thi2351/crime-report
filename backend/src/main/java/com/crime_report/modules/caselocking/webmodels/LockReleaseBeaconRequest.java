package com.crime_report.modules.caselocking.webmodels;

import java.util.UUID;

public record LockReleaseBeaconRequest(UUID officerId, String lockToken) {
}
