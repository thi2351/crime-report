package com.crime_report.modules.reportCase.lifecycle;

import com.crime_report.modules.auth.domain.AccountType;
import com.crime_report.modules.auth.domain.CurrentUser;
import com.crime_report.modules.auth.domain.Jurisdiction;
import com.crime_report.modules.auth.domain.RoleCode;
import com.crime_report.shared.exception.ValidatorException;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CommanderStaffPolicyTest {

	private final CommanderStaffPolicy policy = new CommanderStaffPolicy();

	@Test
	void adminWithoutJurisdictionCanManageStaff() {
		var admin = new CurrentUser(
				UUID.randomUUID(),
				"admin.demo",
				AccountType.INTERNAL,
				List.of(RoleCode.ADMIN),
				List.of());

		assertThatCode(() -> policy.requireCanManageStaff(admin, caseRow("12", "7948")))
				.doesNotThrowAnyException();
	}

	@Test
	void wardCommanderCanManageStaffInOwnWard() {
		var commander = commander(new Jurisdiction("WARD", "12", null, "7948", UUID.randomUUID()));

		assertThatCode(() -> policy.requireCanManageStaff(commander, caseRow("12", "7948")))
				.doesNotThrowAnyException();
	}

	@Test
	void wardCommanderCannotManageStaffInAnotherWard() {
		var commander = commander(new Jurisdiction("WARD", "12", null, "7948", UUID.randomUUID()));

		assertThatThrownBy(() -> policy.requireCanManageStaff(commander, caseRow("12", "2572")))
				.isInstanceOf(ValidatorException.class);
	}

	@Test
	void dutyOfficerCannotManageStaff() {
		var officer = new CurrentUser(
				UUID.randomUUID(),
				"officer.demo",
				AccountType.INTERNAL,
				List.of(RoleCode.DUTY_OFFICER),
				List.of(new Jurisdiction("WARD", "12", null, "7948", UUID.randomUUID())));

		assertThatThrownBy(() -> policy.requireCanManageStaff(officer, caseRow("12", "7948")))
				.isInstanceOf(ValidatorException.class);
	}

	private static CurrentUser commander(Jurisdiction jurisdiction) {
		return new CurrentUser(
				UUID.randomUUID(),
				"commander.demo",
				AccountType.INTERNAL,
				List.of(RoleCode.COMMANDER),
				List.of(jurisdiction));
	}

	private static ReportCaseRow caseRow(String provinceCode, String wardCode) {
		Instant now = Instant.parse("2026-04-01T10:00:00Z");
		return new ReportCaseRow(
				UUID.randomUUID(),
				"RC-TEST",
				UUID.randomUUID(),
				"test",
				now,
				now,
				InternalCaseStatus.VERIFYING.name(),
				false,
				false,
				false,
				null,
				null,
				null,
				null,
				provinceCode,
				wardCode,
				"addr",
				null,
				null,
				null,
				1,
				now);
	}
}
