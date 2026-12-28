package com.crime_report.modules.urgencyscoring.business.query;

import com.crime_report.modules.urgencyscoring.docentities.repository.UrgencyCriterionJdbcRepository;
import com.crime_report.modules.urgencyscoring.webmodels.UrgencyCriterionMapper;
import com.crime_report.modules.urgencyscoring.webmodels.UrgencyCriterionResponse;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class ListUrgencyCriteriaQueryHandler {

	private final UrgencyCriterionJdbcRepository criterionRepository;

	public ListUrgencyCriteriaQueryHandler(UrgencyCriterionJdbcRepository criterionRepository) {
		this.criterionRepository = criterionRepository;
	}

	@Transactional(readOnly = true)
	public List<UrgencyCriterionResponse> handle() {
		return criterionRepository.findAllOrderBySortOrder().stream()
				.map(UrgencyCriterionMapper::toResponse)
				.toList();
	}
}
