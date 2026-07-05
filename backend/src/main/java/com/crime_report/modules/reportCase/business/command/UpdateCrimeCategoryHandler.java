package com.crime_report.modules.reportCase.business.command;

import com.crime_report.shared.exception.CrimeCategoryErrors;
import com.crime_report.shared.exception.ReportCaseErrors;

import com.crime_report.modules.auth.service.CurrentUserService;
import com.crime_report.modules.reportCase.business.query.ListAdminCrimeCategoriesQueryHandler;
import com.crime_report.modules.reportCase.docEntities.CrimeCategoryEntity;
import com.crime_report.modules.reportCase.docEntities.repository.CrimeCategoryJpaRepository;
import com.crime_report.modules.reportCase.service.CategoryChangeAuditWriter;
import com.crime_report.modules.reportCase.webModels.AdminCategoryResponse;
import com.crime_report.modules.urgencyscoring.service.CategoryUrgencyCriterionService;
import com.crime_report.modules.urgencyscoring.domain.UrgencyLevel;
import com.crime_report.modules.urgencyscoring.domain.RuleBasedUrgencyScorer;
import com.crime_report.shared.exception.Errors;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

@Service
public class UpdateCrimeCategoryHandler {

	private final CrimeCategoryJpaRepository categoryRepository;
	private final CategoryChangeAuditWriter auditWriter;
	private final CurrentUserService currentUserService;

	private final CategoryUrgencyCriterionService categoryCriterionService;
	private final ListAdminCrimeCategoriesQueryHandler listHandler;

	public UpdateCrimeCategoryHandler(CrimeCategoryJpaRepository categoryRepository,
			CategoryChangeAuditWriter auditWriter,
			CurrentUserService currentUserService,
			CategoryUrgencyCriterionService categoryCriterionService,
			ListAdminCrimeCategoriesQueryHandler listHandler) {
		this.categoryRepository = categoryRepository;
		this.auditWriter = auditWriter;
		this.currentUserService = currentUserService;
		this.categoryCriterionService = categoryCriterionService;
		this.listHandler = listHandler;
	}

	@Transactional
	@PreAuthorize("hasAuthority('crime_category:manage')")
	public AdminCategoryResponse handle(UpdateCrimeCategoryCommand command) {
		var entity = categoryRepository.findById(command.categoryId())
				.filter(c -> c.getDeletedAt() == null)
				.orElseThrow(() -> Errors.notFound(CrimeCategoryErrors.CRIME_CATEGORY_NOT_FOUND));

		if (command.defaultUrgencyLevel() != null) {
			try {
				UrgencyLevel.valueOf(command.defaultUrgencyLevel().toUpperCase());
			} catch (IllegalArgumentException e) {
				throw Errors.badRequest(ReportCaseErrors.INVALID_URGENCY_LEVEL);
			}
		}

		var actor = currentUserService.requireCurrentUser();
		CrimeCategoryEntity before = snapshot(entity);

		if (command.name() != null) entity.setName(command.name());
		if (command.description() != null) entity.setDescription(command.description());
		if (command.defaultUrgencyLevel() != null)
			entity.setDefaultUrgencyLevel(command.defaultUrgencyLevel().toUpperCase());
		if (command.baseUrgencyScore() != null) {
			if (command.baseUrgencyScore() < 0 || command.baseUrgencyScore() > 100) {
				throw Errors.badRequest(ReportCaseErrors.INVALID_BASE_URGENCY_SCORE);
			}
			entity.setBaseUrgencyScore(command.baseUrgencyScore());
		} else if (command.defaultUrgencyLevel() != null) {
			entity.setBaseUrgencyScore(
					RuleBasedUrgencyScorer.defaultBaseScoreForLevel(command.defaultUrgencyLevel()));
		}
		if (command.defaultDepartmentType() != null)
			entity.setDefaultDepartmentType(command.defaultDepartmentType());
		if (command.active() != null) entity.setActive(command.active());
		entity.setUpdatedAt(Instant.now());

		if (command.enabledCriterionCodes() != null) {
			categoryCriterionService.replaceEnabledCodes(entity.getId(), command.enabledCriterionCodes());
		}

		entity = categoryRepository.save(entity);
		auditWriter.write(actor.id(), "UPDATE", before, entity);

		return listHandler.toResponse(entity);
	}

	private static CrimeCategoryEntity snapshot(CrimeCategoryEntity src) {
		var copy = new CrimeCategoryEntity();
		copy.setId(src.getId());
		copy.setCode(src.getCode());
		copy.setName(src.getName());
		copy.setDescription(src.getDescription());
		copy.setDefaultUrgencyLevel(src.getDefaultUrgencyLevel());
		copy.setBaseUrgencyScore(src.getBaseUrgencyScore());
		copy.setDefaultDepartmentType(src.getDefaultDepartmentType());
		copy.setActive(src.isActive());
		copy.setCreatedAt(src.getCreatedAt());
		copy.setUpdatedAt(src.getUpdatedAt());
		copy.setDeletedAt(src.getDeletedAt());
		return copy;
	}
}
