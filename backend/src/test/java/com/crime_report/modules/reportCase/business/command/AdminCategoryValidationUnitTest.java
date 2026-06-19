package com.crime_report.modules.reportCase.business.command;

import com.crime_report.modules.auth.service.CurrentUserService;
import com.crime_report.modules.reportCase.docEntities.CrimeCategoryEntity;
import com.crime_report.modules.reportCase.docEntities.repository.CrimeCategoryJpaRepository;
import com.crime_report.modules.reportCase.service.CategoryChangeAuditWriter;
import com.crime_report.shared.exception.ValidatorException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class AdminCategoryValidationUnitTest {

	private CrimeCategoryJpaRepository categoryRepository;
	private CategoryChangeAuditWriter auditWriter;
	private CurrentUserService currentUserService;

	private CreateCrimeCategoryHandler createHandler;
	private UpdateCrimeCategoryHandler updateHandler;
	private DeactivateCrimeCategoryHandler deactivateHandler;

	@BeforeEach
	void setUp() {
		categoryRepository = mock(CrimeCategoryJpaRepository.class);
		auditWriter = mock(CategoryChangeAuditWriter.class);
		currentUserService = mock(CurrentUserService.class);

		createHandler = new CreateCrimeCategoryHandler(categoryRepository, auditWriter, currentUserService);
		updateHandler = new UpdateCrimeCategoryHandler(categoryRepository, auditWriter, currentUserService);
		deactivateHandler = new DeactivateCrimeCategoryHandler(categoryRepository, auditWriter, currentUserService);
	}

	@Test
	void duplicateCodeRejectedOnCreate() {
		when(categoryRepository.existsByCode("DUPLICATE")).thenReturn(true);

		assertThatThrownBy(() -> createHandler.handle(
				new CreateCrimeCategoryCommand("DUPLICATE", "Name", null, "LOW", "POLICE", true)))
				.isInstanceOf(ValidatorException.class)
				.satisfies(e -> assertThat(((ValidatorException) e).getErrors())
						.anySatisfy(err -> assertThat(err.code()).isEqualTo("duplicate")));
	}

	@Test
	void invalidUrgencyLevelRejectedOnCreate() {
		when(categoryRepository.existsByCode(any())).thenReturn(false);

		assertThatThrownBy(() -> createHandler.handle(
				new CreateCrimeCategoryCommand("CODE", "Name", null, "EXTREME", "POLICE", true)))
				.isInstanceOf(ValidatorException.class)
				.satisfies(e -> assertThat(((ValidatorException) e).getErrors())
						.anySatisfy(err -> assertThat(err.field()).isEqualTo("urgencyLevel")));
	}

	@Test
	void deactivateNotFoundReturns404() {
		when(categoryRepository.findById(any())).thenReturn(Optional.empty());

		assertThatThrownBy(() -> deactivateHandler.handle(
				new DeactivateCrimeCategoryCommand(UUID.randomUUID())))
				.isInstanceOf(ValidatorException.class)
				.satisfies(e -> assertThat(((ValidatorException) e).getHttpCode().value()).isEqualTo(404));
	}

	@Test
	void updateNotFoundReturns404() {
		when(categoryRepository.findById(any())).thenReturn(Optional.empty());

		assertThatThrownBy(() -> updateHandler.handle(
				new UpdateCrimeCategoryCommand(UUID.randomUUID(), "Name", null, null, null, null)))
				.isInstanceOf(ValidatorException.class)
				.satisfies(e -> assertThat(((ValidatorException) e).getHttpCode().value()).isEqualTo(404));
	}

	@Test
	void codeNormalizedToUpperCaseBeforeDuplicateCheck() {
		when(categoryRepository.existsByCode("LOWER")).thenReturn(true);

		assertThatThrownBy(() -> createHandler.handle(
				new CreateCrimeCategoryCommand("lower", "Name", null, "LOW", "POLICE", true)))
				.isInstanceOf(ValidatorException.class)
				.satisfies(e -> assertThat(((ValidatorException) e).getErrors())
						.anySatisfy(err -> assertThat(err.code()).isEqualTo("duplicate")));
	}
}
