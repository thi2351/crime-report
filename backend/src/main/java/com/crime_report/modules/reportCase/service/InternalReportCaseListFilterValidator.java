package com.crime_report.modules.reportCase.service;

import com.crime_report.shared.exception.ReportCaseErrors;

import com.crime_report.modules.auth.service.CurrentUserService;
import com.crime_report.modules.reportCase.business.query.GetInternalReportCasesQuery;
import com.crime_report.modules.reportCase.docEntities.repository.CrimeCategoryJpaRepository;
import com.crime_report.modules.reportCase.domain.InternalCaseStatus;
import com.crime_report.modules.reportCase.domain.InternalReportCaseListFilter;
import com.crime_report.modules.reportCase.domain.InternalReportCaseSortKey;
import com.crime_report.modules.reportCase.domain.UnitQueuePhase;
import com.crime_report.modules.urgencyscoring.domain.UrgencyLevel;
import com.crime_report.shared.exception.ErrorItem;
import com.crime_report.shared.exception.Errors;
import com.crime_report.shared.pagination.PageRequest;
import com.crime_report.shared.pagination.SortDirection;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.UUID;

@Component
public class InternalReportCaseListFilterValidator {

	private static final int MAX_SEARCH_LENGTH = 100;

	private final CrimeCategoryJpaRepository categoryRepository;
	private final CurrentUserService currentUserService;
	private final InternalReportCaseLocationFilterPolicy locationFilterPolicy;
	private final UnitQueueListFilterPolicy unitQueueListFilterPolicy;

	public InternalReportCaseListFilterValidator(
			CrimeCategoryJpaRepository categoryRepository,
			CurrentUserService currentUserService,
			InternalReportCaseLocationFilterPolicy locationFilterPolicy,
			UnitQueueListFilterPolicy unitQueueListFilterPolicy) {
		this.categoryRepository = categoryRepository;
		this.currentUserService = currentUserService;
		this.locationFilterPolicy = locationFilterPolicy;
		this.unitQueueListFilterPolicy = unitQueueListFilterPolicy;
	}

	public GetInternalReportCasesQuery validateAndBuild(
			int page,
			int size,
			String sortKey,
			String sortDirection,
			String status,
			String urgencyLevel,
			String categoryCode,
			String provinceCode,
			String wardCode,
			Instant reportedFrom,
			Instant reportedTo,
			Boolean assignedToMe,
			String search,
			Boolean unitQueue,
			String queuePhase) {
		InternalReportCaseSortKey key = parseSortKey(sortKey);
		SortDirection direction = parseSortDirection(sortDirection);
		UrgencyLevel level = parseUrgencyLevel(urgencyLevel);
		String validatedCategoryCode = validateCategoryCode(categoryCode);
		var user = currentUserService.requireCurrentUser();
		var locationFilter = locationFilterPolicy.validateAndNormalize(user, provinceCode, wardCode);
		validateReportedRange(reportedFrom, reportedTo);
		validateUnitQueueParams(unitQueue, queuePhase, assignedToMe);

		boolean unitQueueActive = Boolean.TRUE.equals(unitQueue);
		UnitQueuePhase resolvedPhase = unitQueueActive ? parseQueuePhase(queuePhase) : null;
		InternalCaseStatus internalStatus = unitQueueActive
				? resolvedPhase.queueStatus()
				: parseStatus(status);
		UUID primaryOfficerId = Boolean.TRUE.equals(assignedToMe) ? user.id() : null;
		UUID queueUnitId = unitQueueActive
				? unitQueueListFilterPolicy.resolveQueueUnitId(user, resolvedPhase)
				: null;
		String searchText = normalizeSearch(search);

		return new GetInternalReportCasesQuery(
				PageRequest.of(page, size),
				key,
				direction,
				new InternalReportCaseListFilter(
						internalStatus,
						level,
						validatedCategoryCode,
						locationFilter.provinceCode(),
						locationFilter.wardCode(),
						reportedFrom,
						reportedTo,
						primaryOfficerId,
						searchText,
						unitQueueActive,
						queueUnitId,
						unitQueueActive));
	}

	private static void validateUnitQueueParams(Boolean unitQueue, String queuePhase, Boolean assignedToMe) {
		if (Boolean.TRUE.equals(unitQueue) && Boolean.TRUE.equals(assignedToMe)) {
			throw Errors.badRequest(ReportCaseErrors.UNIT_QUEUE_REQUIRES_EXCLUSIVE_FILTERS);
		}
		if (queuePhase != null && !queuePhase.isBlank() && !Boolean.TRUE.equals(unitQueue)) {
			throw Errors.badRequest(ReportCaseErrors.QUEUE_PHASE_REQUIRES_UNIT_QUEUE);
		}
	}

	private static UnitQueuePhase parseQueuePhase(String queuePhase) {
		if (queuePhase == null || queuePhase.isBlank()) {
			return UnitQueuePhase.VERIFICATION;
		}
		try {
			return UnitQueuePhase.valueOf(queuePhase.trim().toUpperCase());
		} catch (IllegalArgumentException ex) {
			throw Errors.badRequest(ReportCaseErrors.INVALID_QUEUE_PHASE);
		}
	}

	private static String normalizeSearch(String search) {
		if (search == null || search.isBlank()) {
			return null;
		}
		String trimmed = search.trim();
		if (trimmed.length() > MAX_SEARCH_LENGTH) {
			throw Errors.badRequest(new ErrorItem(
					"search", "too_long", "Search text must be at most " + MAX_SEARCH_LENGTH + " characters"));
		}
		return trimmed;
	}

	private static InternalReportCaseSortKey parseSortKey(String sortKey) {
		InternalReportCaseSortKey parsed = InternalReportCaseSortKey.fromParam(sortKey);
		if (parsed == null) {
			throw Errors.badRequest(ReportCaseErrors.INVALID_SORT_KEY);
		}
		return parsed;
	}

	private static SortDirection parseSortDirection(String sortDirection) {
		if (sortDirection == null || sortDirection.isBlank()) {
			return SortDirection.DESC;
		}
		if ("asc".equalsIgnoreCase(sortDirection)) {
			return SortDirection.ASC;
		}
		if ("desc".equalsIgnoreCase(sortDirection)) {
			return SortDirection.DESC;
		}
		throw Errors.badRequest(ReportCaseErrors.INVALID_SORT_DIRECTION);
	}

	private static InternalCaseStatus parseStatus(String status) {
		if (status == null || status.isBlank()) {
			return null;
		}
		try {
			return InternalCaseStatus.valueOf(status.trim().toUpperCase());
		} catch (IllegalArgumentException ex) {
			throw Errors.badRequest(ReportCaseErrors.INVALID_INTERNAL_STATUS);
		}
	}

	private static UrgencyLevel parseUrgencyLevel(String urgencyLevel) {
		if (urgencyLevel == null || urgencyLevel.isBlank()) {
			return null;
		}
		try {
			return UrgencyLevel.valueOf(urgencyLevel.trim().toUpperCase());
		} catch (IllegalArgumentException ex) {
			throw Errors.badRequest(ReportCaseErrors.INVALID_URGENCY_LEVEL);
		}
	}

	private String validateCategoryCode(String categoryCode) {
		if (categoryCode == null || categoryCode.isBlank()) {
			return null;
		}
		String code = categoryCode.trim();
		boolean valid = categoryRepository.findByCode(code)
				.filter(category -> category.isActive() && category.getDeletedAt() == null)
				.isPresent();
		if (!valid) {
			throw Errors.badRequest(new ErrorItem(
					"categoryCode", "invalid", "Unknown or inactive crime category: " + code));
		}
		return code;
	}

	private static void validateReportedRange(Instant reportedFrom, Instant reportedTo) {
		if (reportedFrom != null && reportedTo != null && reportedFrom.isAfter(reportedTo)) {
			throw Errors.badRequest(ReportCaseErrors.INVALID_REPORTED_RANGE);
		}
	}
}
