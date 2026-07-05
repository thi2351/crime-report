package com.crime_report.modules.reportCase.business.query;

import com.crime_report.modules.reportCase.docEntities.CrimeCategoryEntity;
import com.crime_report.modules.reportCase.docEntities.repository.CrimeCategoryJpaRepository;
import com.crime_report.modules.reportCase.webModels.AdminCategoryResponse;
import com.crime_report.modules.urgencyscoring.service.CategoryUrgencyCriterionService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class ListAdminCrimeCategoriesQueryHandler {

	private final CrimeCategoryJpaRepository categoryRepository;
	private final CategoryUrgencyCriterionService categoryCriterionService;

	public ListAdminCrimeCategoriesQueryHandler(
			CrimeCategoryJpaRepository categoryRepository,
			CategoryUrgencyCriterionService categoryCriterionService) {
		this.categoryRepository = categoryRepository;
		this.categoryCriterionService = categoryCriterionService;
	}

	@Transactional(readOnly = true)
	@PreAuthorize("hasAuthority('crime_category:manage')")
	public List<AdminCategoryResponse> handle() {
		return categoryRepository.findAllByDeletedAtIsNull().stream()
				.map(this::toResponse)
				.toList();
	}

	public AdminCategoryResponse toResponse(CrimeCategoryEntity e) {
		return new AdminCategoryResponse(
				e.getId(),
				e.getCode(),
				e.getName(),
				e.getDescription(),
				e.getDefaultUrgencyLevel(),
				e.getBaseUrgencyScore(),
				e.getDefaultDepartmentType(),
				e.isActive(),
				categoryCriterionService.getEnabledCodes(e.getId()),
				e.getCreatedAt(),
				e.getUpdatedAt(),
				e.getDeletedAt());
	}

	public static AdminCategoryResponse toResponse(CrimeCategoryEntity e, List<String> enabledCodes) {
		return new AdminCategoryResponse(
				e.getId(),
				e.getCode(),
				e.getName(),
				e.getDescription(),
				e.getDefaultUrgencyLevel(),
				e.getBaseUrgencyScore(),
				e.getDefaultDepartmentType(),
				e.isActive(),
				enabledCodes,
				e.getCreatedAt(),
				e.getUpdatedAt(),
				e.getDeletedAt());
	}
}
