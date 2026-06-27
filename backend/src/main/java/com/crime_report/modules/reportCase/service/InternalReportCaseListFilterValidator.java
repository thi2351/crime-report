package com.crime_report.modules.reportCase.service;

import com.crime_report.shared.exception.ReportCaseErrors;

import com.crime_report.modules.auth.service.CurrentUserService;
import com.crime_report.modules.reportCase.business.query.GetInternalReportCasesQuery;
import com.crime_report.modules.reportCase.docEntities.repository.CrimeCategoryJpaRepository;
import com.crime_report.modules.reportCase.domain.InternalCaseStatus;
import com.crime_report.modules.reportCase.domain.InternalReportCaseListFilter;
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

	public InternalReportCaseListFilterValidator(
			CrimeCategoryJpaRepository categoryRepository,
			CurrentUserService currentUserService,
			InternalReportCaseLocationFilterPolicy locationFilterPolicy) {
		this.categoryRepository = categoryRepository;
		this.currentUserService = currentUserService;
		this.locationFilterPolicy = locationFilterPolicy;
	}

	public GetInternalReportCasesQuery validateAndBuild(
			int page,
			int size,
			String sortDirection,
			String status,
			String urgencyLevel,
			String categoryCode,
			String provinceCode,
			String wardCode,
			Instant reportedFrom,
			Instant reportedTo,
			Boolean assignedToMe,
			String search) {
		SortDirection direction = parseSortDirection(sortDirection);
		InternalCaseStatus internalStatus = parseStatus(status);
		UrgencyLevel level = parseUrgencyLevel(urgencyLevel);
		String validatedCategoryCode = validateCategoryCode(categoryCode);
		var user = currentUserService.requireCurrentUser();
		var locationFilter = locationFilterPolicy.validateAndNormalize(user, provinceCode, wardCode);
		validateReportedRange(reportedFrom, reportedTo);
		UUID primaryOfficerId = Boolean.TRUE.equals(assignedToMe) ? user.id() : null;
		String searchText = normalizeSearch(search);

		return new GetInternalReportCasesQuery(
				PageRequest.of(page, size),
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
						searchText));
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
