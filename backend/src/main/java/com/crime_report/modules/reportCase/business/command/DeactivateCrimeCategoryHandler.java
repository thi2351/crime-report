package com.crime_report.modules.reportCase.business.command;

import com.crime_report.shared.exception.CrimeCategoryErrors;

import com.crime_report.modules.auth.service.CurrentUserService;
import com.crime_report.modules.reportCase.docEntities.CrimeCategoryEntity;
import com.crime_report.modules.reportCase.docEntities.repository.CrimeCategoryJpaRepository;
import com.crime_report.modules.reportCase.service.CategoryChangeAuditWriter;
import com.crime_report.shared.exception.Errors;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

@Service
public class DeactivateCrimeCategoryHandler {

	private final CrimeCategoryJpaRepository categoryRepository;
	private final CategoryChangeAuditWriter auditWriter;
	private final CurrentUserService currentUserService;

	public DeactivateCrimeCategoryHandler(CrimeCategoryJpaRepository categoryRepository,
			CategoryChangeAuditWriter auditWriter,
			CurrentUserService currentUserService) {
		this.categoryRepository = categoryRepository;
		this.auditWriter = auditWriter;
		this.currentUserService = currentUserService;
	}

	@Transactional
	@PreAuthorize("hasAuthority('crime_category:manage')")
	public void handle(DeactivateCrimeCategoryCommand command) {
		var entity = categoryRepository.findById(command.categoryId())
				.filter(c -> c.getDeletedAt() == null)
				.orElseThrow(() -> Errors.notFound(CrimeCategoryErrors.CRIME_CATEGORY_NOT_FOUND));

		var actor = currentUserService.requireCurrentUser();
		CrimeCategoryEntity before = snapshot(entity);

		Instant now = Instant.now();
		entity.setActive(false);
		entity.setDeletedAt(now);
		entity.setUpdatedAt(now);

		entity = categoryRepository.save(entity);
		auditWriter.write(actor.id(), "DEACTIVATE", before, entity);
	}

	private static CrimeCategoryEntity snapshot(CrimeCategoryEntity src) {
		var copy = new CrimeCategoryEntity();
		copy.setId(src.getId());
		copy.setCode(src.getCode());
		copy.setName(src.getName());
		copy.setDescription(src.getDescription());
		copy.setDefaultUrgencyLevel(src.getDefaultUrgencyLevel());
		copy.setDefaultDepartmentType(src.getDefaultDepartmentType());
		copy.setActive(src.isActive());
		copy.setCreatedAt(src.getCreatedAt());
		copy.setUpdatedAt(src.getUpdatedAt());
		copy.setDeletedAt(src.getDeletedAt());
		return copy;
	}
}
