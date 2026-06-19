package com.crime_report.modules.reportCase.service;

import com.crime_report.modules.reportCase.docEntities.CrimeCategoryEntity;
import com.crime_report.modules.reportCase.docEntities.repository.CrimeCategoryJpaRepository;
import com.crime_report.modules.reportCase.domain.InternalCaseStatus;
import com.crime_report.modules.urgencyscoring.domain.UrgencyLevel;
import com.crime_report.shared.exception.ValidatorException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class InternalReportCaseListFilterValidatorTest {

	@Mock
	private CrimeCategoryJpaRepository categoryRepository;

	@InjectMocks
	private InternalReportCaseListFilterValidator validator;

	@Test
	void buildsQueryWithValidFilters() {
		var category = activeCategory("DRUGS");
		when(categoryRepository.findByCode("DRUGS")).thenReturn(Optional.of(category));

		var query = validator.validateAndBuild(
				0,
				20,
				"desc",
				"NEW",
				"HIGH",
				"DRUGS",
				Instant.parse("2026-01-01T00:00:00Z"),
				Instant.parse("2026-03-01T00:00:00Z"));

		assertThat(query.filter().status()).isEqualTo(InternalCaseStatus.NEW);
		assertThat(query.filter().urgencyLevel()).isEqualTo(UrgencyLevel.HIGH);
		assertThat(query.filter().categoryCode()).isEqualTo("DRUGS");
	}

	@Test
	void rejectsInvalidStatus() {
		assertThatThrownBy(() -> validator.validateAndBuild(
				0, 20, "desc", "NOT_A_STATUS", null, null, null, null))
				.isInstanceOf(ValidatorException.class);
	}

	@Test
	void rejectsInvalidCategory() {
		when(categoryRepository.findByCode("BOGUS")).thenReturn(Optional.empty());

		assertThatThrownBy(() -> validator.validateAndBuild(
				0, 20, "desc", null, null, "BOGUS", null, null))
				.isInstanceOf(ValidatorException.class);
	}

	@Test
	void rejectsInvalidReportedRange() {
		assertThatThrownBy(() -> validator.validateAndBuild(
				0,
				20,
				"desc",
				null,
				null,
				null,
				Instant.parse("2026-03-01T00:00:00Z"),
				Instant.parse("2026-01-01T00:00:00Z")))
				.isInstanceOf(ValidatorException.class);
	}

	@Test
	void rejectsInvalidSortDirection() {
		assertThatThrownBy(() -> validator.validateAndBuild(
				0, 20, "sideways", null, null, null, null, null))
				.isInstanceOf(ValidatorException.class);
	}

	private static CrimeCategoryEntity activeCategory(String code) {
		var entity = new CrimeCategoryEntity();
		entity.setCode(code);
		entity.setActive(true);
		entity.setDeletedAt(null);
		return entity;
	}
}
