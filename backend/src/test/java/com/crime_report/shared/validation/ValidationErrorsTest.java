package com.crime_report.shared.validation;

import com.crime_report.shared.exception.ErrorItem;
import com.crime_report.shared.exception.ValidatorException;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ValidationErrorsTest {

	private static final ErrorItem REQUIRED = new ErrorItem("field", "required", "Required");

	@Test
	void collectsMultipleErrorsBeforeThrowing() {
		assertThatThrownBy(() -> ValidationErrors.create()
				.addIf(true, REQUIRED)
				.addIfBlank(" ", REQUIRED)
				.throwIfAny())
				.isInstanceOf(ValidatorException.class)
				.satisfies(ex -> assertThat(((ValidatorException) ex).getErrors()).hasSize(2));
	}

	@Test
	void throwIfAnyIsNoOpWhenEmpty() {
		assertThatCode(() -> ValidationErrors.create().throwIfAny()).doesNotThrowAnyException();
	}
}
