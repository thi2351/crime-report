package com.crime_report.modules.urgencyscoring.service;

import com.crime_report.modules.urgencyscoring.docentities.repository.CategoryUrgencyCriterionJdbcRepository;
import com.crime_report.modules.urgencyscoring.docentities.repository.UrgencyCriterionJdbcRepository;
import com.crime_report.shared.exception.Errors;
import com.crime_report.shared.exception.ReportCaseErrors;
import org.springframework.stereotype.Service;

import java.util.HashSet;
import java.util.List;
import java.util.UUID;

@Service
public class CategoryUrgencyCriterionService {

	private final UrgencyCriterionJdbcRepository criterionRepository;
	private final CategoryUrgencyCriterionJdbcRepository mappingRepository;

	public CategoryUrgencyCriterionService(
			UrgencyCriterionJdbcRepository criterionRepository,
			CategoryUrgencyCriterionJdbcRepository mappingRepository) {
		this.criterionRepository = criterionRepository;
		this.mappingRepository = mappingRepository;
	}

	public List<String> getEnabledCodes(UUID categoryId) {
		return mappingRepository.findEnabledCodesByCategoryId(categoryId);
	}

	public void enableAllActiveForNewCategory(UUID categoryId) {
		mappingRepository.enableAllActiveCriteriaForCategory(categoryId);
	}

	public void enableCriterionForAllCategories(String criterionCode) {
		mappingRepository.enableCriterionForAllCategories(criterionCode.trim().toUpperCase());
	}

	public void replaceEnabledCodes(UUID categoryId, List<String> codes) {
		if (codes == null) {
			return;
		}
		var normalized = codes.stream().map(c -> c.trim().toUpperCase()).distinct().toList();
		var seen = new HashSet<String>();
		for (String code : normalized) {
			if (!seen.add(code)) {
				continue;
			}
			var criterion = criterionRepository.findByCode(code)
					.orElseThrow(() -> Errors.badRequest(ReportCaseErrors.UNKNOWN_URGENCY_CRITERION));
			if (!criterion.active()) {
				throw Errors.badRequest(ReportCaseErrors.INACTIVE_URGENCY_CRITERION);
			}
		}
		mappingRepository.replaceEnabledCodes(categoryId, normalized);
	}
}
