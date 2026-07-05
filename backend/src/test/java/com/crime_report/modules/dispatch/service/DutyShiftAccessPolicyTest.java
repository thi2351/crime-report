package com.crime_report.modules.dispatch.service;

import com.crime_report.modules.auth.domain.AccountType;
import com.crime_report.modules.auth.domain.CurrentUser;
import com.crime_report.modules.auth.domain.Jurisdiction;
import com.crime_report.modules.auth.domain.RoleCode;
import com.crime_report.modules.dispatch.docentities.repository.DispatchQueryRepository;
import com.crime_report.modules.dispatch.domain.ActiveDutyShift;
import com.crime_report.modules.reportCase.domain.PoliceUnitRow;
import com.crime_report.modules.reportCase.domain.UnitLevel;
import com.crime_report.modules.reportCase.domain.UnitType;
import com.crime_report.shared.exception.ReportCaseErrors;
import com.crime_report.shared.exception.ValidatorException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DutyShiftAccessPolicyTest {

	private static final UUID USER_ID = UUID.fromString("b0000001-0000-4000-8000-000000000099");
	private static final UUID UNIT_W7948 = UUID.fromString("f0000001-0000-4000-8000-000000000001");
	private static final UUID UNIT_W2572 = UUID.fromString("f0000001-0000-4000-8000-000000000003");

	@Mock
	private DispatchQueryRepository dispatchQueryRepository;

	private DutyShiftAccessPolicy policy;

	@BeforeEach
	void setUp() {
		policy = new DutyShiftAccessPolicy(dispatchQueryRepository);
	}

	@Test
	void adminCanViewAndManageAnyUnit() {
		var admin = user(RoleCode.ADMIN, List.of());
		var wardUnit = wardUnit(UNIT_W7948, "7948");

		assertThatCode(() -> policy.requireCanViewUnitShifts(admin, wardUnit)).doesNotThrowAnyException();
		assertThatCode(() -> policy.requireCanManageUnitShifts(admin, wardUnit)).doesNotThrowAnyException();
		assertThat(policy.canViewUnitShifts(admin, wardUnit)).isTrue();
		assertThat(policy.canManageUnitShifts(admin, wardUnit)).isTrue();
	}

	@Test
	void commanderInWardScopeCanViewAndManage() {
		var commander = user(
				RoleCode.COMMANDER,
				List.of(new Jurisdiction("WARD", "12", null, "7948", UNIT_W7948)));
		var wardUnit = wardUnit(UNIT_W7948, "7948");

		assertThatCode(() -> policy.requireCanViewUnitShifts(commander, wardUnit)).doesNotThrowAnyException();
		assertThatCode(() -> policy.requireCanManageUnitShifts(commander, wardUnit)).doesNotThrowAnyException();
	}

	@Test
	void commanderOutOfScopeDenied() {
		var commander = user(
				RoleCode.COMMANDER,
				List.of(new Jurisdiction("WARD", "12", null, "2572", UNIT_W2572)));
		var otherWard = wardUnit(UNIT_W7948, "7948");

		assertForbidden(() -> policy.requireCanViewUnitShifts(commander, otherWard));
		assertForbidden(() -> policy.requireCanManageUnitShifts(commander, otherWard));
	}

	@Test
	void dutyOfficerHomeUnitCanViewNotManage() {
		var officer = user(
				RoleCode.DUTY_OFFICER,
				List.of(new Jurisdiction("WARD", "12", null, "7948", UNIT_W7948)));
		var wardUnit = wardUnit(UNIT_W7948, "7948");

		assertThatCode(() -> policy.requireCanViewUnitShifts(officer, wardUnit)).doesNotThrowAnyException();
		assertForbidden(() -> policy.requireCanManageUnitShifts(officer, wardUnit));
		assertThat(policy.isUnitMember(officer, UNIT_W7948)).isTrue();
	}

	@Test
	void investigatorOnActiveShiftAtUnitCanView() {
		var investigator = user(
				RoleCode.INVESTIGATOR,
				List.of(new Jurisdiction("WARD", "12", null, "2572", UNIT_W2572)));
		var onDutyUnit = wardUnit(UNIT_W7948, "7948");

		when(dispatchQueryRepository.findActiveShiftForUser(USER_ID))
				.thenReturn(Optional.of(new ActiveDutyShift(
						UNIT_W7948, "CAP", "7948", Instant.parse("2027-01-01T00:00:00Z"), "INVESTIGATOR")));

		assertThatCode(() -> policy.requireCanViewUnitShifts(investigator, onDutyUnit)).doesNotThrowAnyException();
		assertThat(policy.isUnitMember(investigator, UNIT_W7948)).isTrue();
		assertForbidden(() -> policy.requireCanManageUnitShifts(investigator, onDutyUnit));
	}

	@Test
	void officerAtOtherUnitDenied() {
		var officer = user(
				RoleCode.DUTY_OFFICER,
				List.of(new Jurisdiction("WARD", "12", null, "2572", UNIT_W2572)));
		var otherUnit = wardUnit(UNIT_W7948, "7948");

		when(dispatchQueryRepository.findActiveShiftForUser(USER_ID)).thenReturn(Optional.empty());

		assertForbidden(() -> policy.requireCanViewUnitShifts(officer, otherUnit));
		assertThat(policy.isUnitMember(officer, UNIT_W7948)).isFalse();
	}

	private static void assertForbidden(Runnable action) {
		assertThatThrownBy(action::run)
				.isInstanceOf(ValidatorException.class)
				.satisfies(ex -> assertThat(((ValidatorException) ex).getErrors())
						.contains(ReportCaseErrors.JURISDICTION_DENIED));
	}

	private static CurrentUser user(RoleCode role, List<Jurisdiction> jurisdictions) {
		return new CurrentUser(USER_ID, "test.user", AccountType.INTERNAL, List.of(role), jurisdictions);
	}

	private static PoliceUnitRow wardUnit(UUID id, String wardCode) {
		return new PoliceUnitRow(
				id,
				"UNIT-TEST",
				"Test CAP",
				UnitLevel.WARD,
				UnitType.GENERAL_POLICE,
				null,
				"12",
				wardCode);
	}
}
