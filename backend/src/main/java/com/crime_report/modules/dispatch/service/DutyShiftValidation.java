package com.crime_report.modules.dispatch.service;

import com.crime_report.modules.dispatch.docentities.repository.DutyShiftJdbcRepository;
import com.crime_report.shared.exception.DutyShiftErrors;
import com.crime_report.shared.exception.Errors;

import java.time.Instant;
import java.util.Set;
import java.util.UUID;

public final class DutyShiftValidation {

	private static final Set<String> ALLOWED_ROLES = Set.of("DUTY_OFFICER", "INVESTIGATOR");

	private DutyShiftValidation() {
	}

	public static void requireValidTimeRange(Instant startsAt, Instant endsAt) {
		if (!endsAt.isAfter(startsAt)) {
			throw Errors.badRequest(DutyShiftErrors.DUTY_SHIFT_INVALID_TIME_RANGE);
		}
	}

	public static void requireValidRole(String roleOnDuty) {
		if (roleOnDuty == null || !ALLOWED_ROLES.contains(roleOnDuty)) {
			throw Errors.badRequest(DutyShiftErrors.DUTY_SHIFT_INVALID_ROLE);
		}
	}

	public static void requireOfficerInUnit(DutyShiftJdbcRepository repository, UUID userId, UUID unitId) {
		if (!repository.isOfficerInUnit(userId, unitId)) {
			throw Errors.badRequest(DutyShiftErrors.DUTY_SHIFT_OFFICER_NOT_IN_UNIT);
		}
	}

	public static void requireNoOverlap(
			DutyShiftJdbcRepository repository,
			UUID userId,
			UUID excludeShiftId,
			Instant startsAt,
			Instant endsAt) {
		if (repository.existsOverlap(userId, excludeShiftId, startsAt, endsAt)) {
			throw Errors.badRequest(DutyShiftErrors.DUTY_SHIFT_OVERLAP);
		}
	}
}
