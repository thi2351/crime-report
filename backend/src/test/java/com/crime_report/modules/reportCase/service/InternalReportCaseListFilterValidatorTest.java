package com.crime_report.modules.reportCase.service;

import com.crime_report.modules.auth.domain.AccountType;
import com.crime_report.modules.auth.domain.CurrentUser;
import com.crime_report.modules.auth.service.CurrentUserService;
import com.crime_report.modules.reportCase.docEntities.CrimeCategoryEntity;
import com.crime_report.modules.reportCase.docEntities.repository.CrimeCategoryJpaRepository;
import com.crime_report.modules.reportCase.domain.InternalCaseStatus;
import com.crime_report.modules.reportCase.domain.UnitQueuePhase;
import com.crime_report.modules.urgencyscoring.domain.UrgencyLevel;
import com.crime_report.shared.exception.ValidatorException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class InternalReportCaseListFilterValidatorTest {

	private static final UUID QUEUE_UNIT_ID = UUID.fromString("f0000001-0000-4000-8000-000000000001");

	@Mock
	private CrimeCategoryJpaRepository categoryRepository;

	@Mock
	private CurrentUserService currentUserService;

	@Mock
	private InternalReportCaseLocationFilterPolicy locationFilterPolicy;

	@Mock
	private UnitQueueListFilterPolicy unitQueueListFilterPolicy;

	@InjectMocks
	private InternalReportCaseListFilterValidator validator;

	@BeforeEach
	void stubUserAndLocation() {
		lenient().when(currentUserService.requireCurrentUser()).thenReturn(new CurrentUser(
				UUID.randomUUID(), "officer.demo", AccountType.INTERNAL, List.of(), List.of()));
		lenient().when(locationFilterPolicy.validateAndNormalize(any(), isNull(), isNull()))
				.thenReturn(new InternalReportCaseLocationFilterPolicy.ValidatedLocationFilter(null, null));
		lenient().when(unitQueueListFilterPolicy.resolveQueueUnitId(any(), eq(UnitQueuePhase.VERIFICATION)))
				.thenReturn(QUEUE_UNIT_ID);
		lenient().when(unitQueueListFilterPolicy.resolveQueueUnitId(any(), eq(UnitQueuePhase.INVESTIGATION)))
				.thenReturn(QUEUE_UNIT_ID);
	}

	@Test
	void buildsQueryWithValidFilters() {
		var category = activeCategory("DRUGS");
		when(categoryRepository.findByCode("DRUGS")).thenReturn(Optional.of(category));
		when(locationFilterPolicy.validateAndNormalize(any(), isNull(), isNull()))
				.thenReturn(new InternalReportCaseLocationFilterPolicy.ValidatedLocationFilter(null, null));

		var query = validator.validateAndBuild(
				0,
				20,
				null,
				"desc",
				"NEW",
				"HIGH",
				"DRUGS",
				null,
				null,
				Instant.parse("2026-01-01T00:00:00Z"),
				Instant.parse("2026-03-01T00:00:00Z"),
				null,
				null,
				null,
				null);

		assertThat(query.filter().status()).isEqualTo(InternalCaseStatus.NEW);
		assertThat(query.filter().urgencyLevel()).isEqualTo(UrgencyLevel.HIGH);
		assertThat(query.filter().categoryCode()).isEqualTo("DRUGS");
	}

	@Test
	void rejectsInvalidStatus() {
		assertThatThrownBy(() -> validator.validateAndBuild(
				0, 20, null, "desc", "NOT_A_STATUS", null, null, null, null, null, null, null, null, null, null))
				.isInstanceOf(ValidatorException.class);
	}

	@Test
	void rejectsInvalidCategory() {
		when(categoryRepository.findByCode("BOGUS")).thenReturn(Optional.empty());

		assertThatThrownBy(() -> validator.validateAndBuild(
				0, 20, null, "desc", null, null, "BOGUS", null, null, null, null, null, null, null, null))
				.isInstanceOf(ValidatorException.class);
	}

	@Test
	void rejectsInvalidReportedRange() {
		assertThatThrownBy(() -> validator.validateAndBuild(
				0,
				20,
				null,
				"desc",
				null,
				null,
				null,
				null,
				null,
				Instant.parse("2026-03-01T00:00:00Z"),
				Instant.parse("2026-01-01T00:00:00Z"),
				null,
				null,
				null,
				null))
				.isInstanceOf(ValidatorException.class);
	}

	@Test
	void rejectsInvalidSortDirection() {
		assertThatThrownBy(() -> validator.validateAndBuild(
				0, 20, null, "sideways", null, null, null, null, null, null, null, null, null, null, null))
				.isInstanceOf(ValidatorException.class);
	}

	@Test
	void rejectsInvalidSortKey() {
		assertThatThrownBy(() -> validator.validateAndBuild(
				0, 20, "bogusColumn", "desc", null, null, null, null, null, null, null, null, null, null, null))
				.isInstanceOf(ValidatorException.class);
	}

	@Test
	void rejectsUnitQueueWithAssignedToMe() {
		assertThatThrownBy(() -> validator.validateAndBuild(
				0, 20, null, "desc", null, null, null, null, null, null, null, true, null, true, null))
				.isInstanceOf(ValidatorException.class);
	}

	@Test
	void rejectsQueuePhaseWithoutUnitQueue() {
		assertThatThrownBy(() -> validator.validateAndBuild(
				0, 20, null, "desc", null, null, null, null, null, null, null, null, null, null, "VERIFICATION"))
				.isInstanceOf(ValidatorException.class);
	}

	@Test
	void rejectsInvalidQueuePhase() {
		assertThatThrownBy(() -> validator.validateAndBuild(
				0, 20, null, "desc", null, null, null, null, null, null, null, null, null, true, "NOT_A_PHASE"))
				.isInstanceOf(ValidatorException.class);
	}

	@Test
	void unitQueueForcesVerificationStatusAndResolvesUnit() {
		var query = validator.validateAndBuild(
				0, 20, null, "desc", "VERIFYING", null, null, null, null, null, null, null, null, true, null);

		assertThat(query.filter().unitQueue()).isTrue();
		assertThat(query.filter().status()).isEqualTo(InternalCaseStatus.NEW);
		assertThat(query.filter().queueUnitId()).isEqualTo(QUEUE_UNIT_ID);
		assertThat(query.filter().unitQueueSort()).isTrue();
	}

	@Test
	void investigationPhaseForcesTransferredStatus() {
		var query = validator.validateAndBuild(
				0, 20, null, "desc", null, null, null, null, null, null, null, null, null, true, "INVESTIGATION");

		assertThat(query.filter().status()).isEqualTo(InternalCaseStatus.TRANSFERRED_TO_INVESTIGATION);
	}

	private static CrimeCategoryEntity activeCategory(String code) {
		var entity = new CrimeCategoryEntity();
		entity.setCode(code);
		entity.setActive(true);
		entity.setDeletedAt(null);
		return entity;
	}
}
