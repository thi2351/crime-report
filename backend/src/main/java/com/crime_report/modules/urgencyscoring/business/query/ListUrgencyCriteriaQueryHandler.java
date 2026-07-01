package com.crime_report.modules.urgencyscoring.business.query;

import com.crime_report.modules.urgencyscoring.docEntities.repository.UrgencyCriterionJdbcRepository;
import com.crime_report.modules.urgencyscoring.webModels.UrgencyCriterionMapper;
import com.crime_report.modules.urgencyscoring.webModels.UrgencyCriterionResponse;
import org.springframework.security.access.prepost.PreAuthorize;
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
	@PreAuthorize("hasAuthority('crime_category:manage')")
	public List<UrgencyCriterionResponse> handle() {
		return criterionRepository.findAllOrderBySortOrder().stream()
				.map(UrgencyCriterionMapper::toResponse)
				.toList();
	}
}
