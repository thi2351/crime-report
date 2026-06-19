package com.crime_report.modules.reportCase.business.query;

import com.crime_report.modules.reportCase.docEntities.CrimeCategoryEntity;
import com.crime_report.modules.reportCase.docEntities.repository.CrimeCategoryJpaRepository;
import com.crime_report.modules.reportCase.webModels.AdminCategoryResponse;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class ListAdminCrimeCategoriesQueryHandler {

	private final CrimeCategoryJpaRepository categoryRepository;

	public ListAdminCrimeCategoriesQueryHandler(CrimeCategoryJpaRepository categoryRepository) {
		this.categoryRepository = categoryRepository;
	}

	@Transactional(readOnly = true)
	@PreAuthorize("hasAuthority('crime_category:manage')")
	public List<AdminCategoryResponse> handle() {
		return categoryRepository.findAllByDeletedAtIsNull().stream()
				.map(ListAdminCrimeCategoriesQueryHandler::toResponse)
				.toList();
	}

	public static AdminCategoryResponse toResponse(CrimeCategoryEntity e) {
		return new AdminCategoryResponse(
				e.getId(),
				e.getCode(),
				e.getName(),
				e.getDescription(),
				e.getDefaultUrgencyLevel(),
				e.getDefaultDepartmentType(),
				e.isActive(),
				e.getCreatedAt(),
				e.getUpdatedAt(),
				e.getDeletedAt());
	}
}
