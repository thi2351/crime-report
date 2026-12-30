package com.crime_report.modules.caselocking.service;

import com.crime_report.modules.caselocking.business.command.AcquireCaseLockResult;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class InMemoryCaseLockServiceUnitTest {

	private static final UUID CASE_ID = UUID.randomUUID();
	private static final UUID OFFICER_ID = UUID.randomUUID();

	@Test
	void validateOwnerLockAllowsMutationWhenNoLockIsHeld() {
		InMemoryCaseLockService service = new InMemoryCaseLockService(120_000L);

		assertThatCode(() -> service.validateOwnerLock(CASE_ID, OFFICER_ID, null))
				.doesNotThrowAnyException();
	}

	@Test
	void validateOwnerLockRejectsBlankTokenWhenOfficerHoldsLock() {
		InMemoryCaseLockService service = new InMemoryCaseLockService(120_000L);
		AcquireCaseLockResult acquired = service.tryAcquire(CASE_ID, OFFICER_ID);
		assertThat(acquired.acquired()).isTrue();

		assertThatThrownBy(() -> service.validateOwnerLock(CASE_ID, OFFICER_ID, null))
				.isInstanceOf(CaseLockException.class)
				.hasMessage("INVALID_TOKEN");
		assertThatThrownBy(() -> service.validateOwnerLock(CASE_ID, OFFICER_ID, ""))
				.isInstanceOf(CaseLockException.class)
				.hasMessage("INVALID_TOKEN");
		assertThatCode(() -> service.validateOwnerLock(CASE_ID, OFFICER_ID, acquired.lockToken()))
				.doesNotThrowAnyException();
	}
}
