package com.crime_report.modules.reportCase.business.command;

import com.crime_report.modules.auth.service.CurrentUserService;
import com.crime_report.modules.reportCase.business.query.ListAdminCrimeCategoriesQueryHandler;
import com.crime_report.modules.reportCase.docEntities.CrimeCategoryEntity;
import com.crime_report.modules.reportCase.docEntities.repository.CrimeCategoryJpaRepository;
import com.crime_report.modules.reportCase.service.CategoryChangeAuditWriter;
import com.crime_report.modules.reportCase.webModels.AdminCategoryResponse;
import com.crime_report.modules.urgencyscoring.domain.RuleBasedUrgencyScorer;
import com.crime_report.modules.urgencyscoring.domain.UrgencyLevel;
import com.crime_report.modules.urgencyscoring.service.CategoryUrgencyCriterionService;
import com.crime_report.shared.exception.CrimeCategoryErrors;
import com.crime_report.shared.exception.Errors;
import com.crime_report.shared.exception.ReportCaseErrors;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

@Service
public class CreateCrimeCategoryHandler {

	private final CrimeCategoryJpaRepository categoryRepository;
	private final CategoryChangeAuditWriter auditWriter;
	private final CurrentUserService currentUserService;
	private final CategoryUrgencyCriterionService categoryCriterionService;
	private final ListAdminCrimeCategoriesQueryHandler listHandler;

	public CreateCrimeCategoryHandler(
			CrimeCategoryJpaRepository categoryRepository,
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
	public AdminCategoryResponse handle(CreateCrimeCategoryCommand command) {
		if (categoryRepository.existsByCode(command.code().toUpperCase())) {
			throw Errors.badRequest(CrimeCategoryErrors.CRIME_CATEGORY_DUPLICATE_CODE);
		}
		validateUrgencyLevel(command.defaultUrgencyLevel());
		int baseScore = resolveBaseScore(command.baseUrgencyScore(), command.defaultUrgencyLevel());

		var actor = currentUserService.requireCurrentUser();
		Instant now = Instant.now();

		var entity = new CrimeCategoryEntity();
		entity.setId(UUID.randomUUID());
		entity.setCode(command.code().toUpperCase());
		entity.setName(command.name());
		entity.setDescription(command.description());
		entity.setDefaultUrgencyLevel(command.defaultUrgencyLevel().toUpperCase());
		entity.setBaseUrgencyScore(baseScore);
		entity.setDefaultDepartmentType(command.defaultDepartmentType());
		entity.setActive(command.active());
		entity.setCreatedAt(now);
		entity.setUpdatedAt(now);

		entity = categoryRepository.save(entity);
		if (command.enabledCriterionCodes() != null) {
			categoryCriterionService.replaceEnabledCodes(entity.getId(), command.enabledCriterionCodes());
		} else {
			categoryCriterionService.enableAllActiveForNewCategory(entity.getId());
		}
		auditWriter.write(actor.id(), "CREATE", null, entity);

		return listHandler.toResponse(entity);
	}

	private static void validateUrgencyLevel(String level) {
		if (level == null) {
			return;
		}
		try {
			UrgencyLevel.valueOf(level.toUpperCase());
		} catch (IllegalArgumentException e) {
			throw Errors.badRequest(ReportCaseErrors.INVALID_URGENCY_LEVEL);
		}
	}

	private static int resolveBaseScore(Integer baseUrgencyScore, String defaultUrgencyLevel) {
		int base = baseUrgencyScore != null
				? baseUrgencyScore
				: RuleBasedUrgencyScorer.defaultBaseScoreForLevel(defaultUrgencyLevel);
		if (base < 0 || base > 100) {
			throw Errors.badRequest(ReportCaseErrors.INVALID_BASE_URGENCY_SCORE);
		}
		return base;
	}
}
