package com.crime_report.modules.reportCase.lifecycle;

import com.crime_report.modules.reportCase.lifecycle.CaseAssignmentJdbcRepository;
import com.crime_report.modules.reportCase.routing.CaseRoutingPolicy;
import com.crime_report.modules.reportCase.routing.CaseRoutingRequestJdbcRepository;
import com.crime_report.modules.anonymity.service.CitizenSubjectLookupKeyResolver;
import com.crime_report.modules.anonymity.service.StubSubjectLookupKeyDeriver;
import com.crime_report.modules.auth.domain.AccountType;
import com.crime_report.modules.auth.domain.CurrentUser;
import com.crime_report.modules.auth.domain.Jurisdiction;
import com.crime_report.modules.auth.domain.RoleCode;
import com.crime_report.modules.reportCase.lifecycle.CitizenCaseLinkJdbcRepository;
import com.crime_report.modules.reportCase.lifecycle.InternalCaseStatus;
import com.crime_report.modules.reportCase.lifecycle.ReportCaseRow;
import com.crime_report.shared.exception.ValidatorException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CaseAccessPolicyTest {

	@Mock
	private CitizenCaseLinkJdbcRepository citizenCaseLinkRepository;

	@Mock
	private com.crime_report.modules.reportCase.routing.CaseRoutingRequestJdbcRepository routingRequestRepository;

	@Mock
	private com.crime_report.modules.reportCase.routing.CaseRoutingPolicy routingPolicy;

	@Mock
	private com.crime_report.modules.reportCase.lifecycle.CaseAssignmentJdbcRepository caseAssignmentRepository;

	@Spy
	private CommanderStaffPolicy commanderStaffPolicy = new CommanderStaffPolicy();

	@Spy
	private StubSubjectLookupKeyDeriver stubDeriver = new StubSubjectLookupKeyDeriver();

	@Spy
	private CitizenSubjectLookupKeyResolver subjectLookupKeyResolver = new CitizenSubjectLookupKeyResolver(stubDeriver);

	@InjectMocks
	private CaseAccessPolicy caseAccessPolicy;

	@Test
	void requireCaseOwnerThrowsNotFoundWhenLinkMissing() {
		UUID userId = UUID.randomUUID();
		UUID caseId = UUID.randomUUID();
		var user = new CurrentUser(userId, "citizen", AccountType.CITIZEN, List.of(RoleCode.CITIZEN), List.of());

		when(citizenCaseLinkRepository.existsByCaseIdAndAnyLookupKey(caseId, List.of("stub-subject:" + userId)))
				.thenReturn(false);

		assertThatThrownBy(() -> caseAccessPolicy.requireCaseOwner(user, caseId))
				.isInstanceOf(ValidatorException.class);
	}

	@Test
	void requireCaseOwnerAllowsLegacyStubLink() {
		UUID userId = UUID.randomUUID();
		UUID caseId = UUID.randomUUID();
		var user = new CurrentUser(userId, "citizen", AccountType.CITIZEN, List.of(RoleCode.CITIZEN), List.of());

		when(citizenCaseLinkRepository.existsByCaseIdAndAnyLookupKey(
				caseId,
				List.of("stub-subject:" + userId)))
				.thenReturn(true);

		assertThatCode(() -> caseAccessPolicy.requireCaseOwner(user, caseId)).doesNotThrowAnyException();
	}

	@Test
	void requireJurisdictionAllowsProvinceScopedCase() {
		var user = provinceCommander();
		var caseRow = caseRow("12", "2572");

		assertThatCode(() -> caseAccessPolicy.requireJurisdiction(user, caseRow)).doesNotThrowAnyException();
	}

	@Test
	void requireJurisdictionDeniesOutOfProvinceCaseForProvinceCommander() {
		var user = provinceCommander();
		var caseRow = caseRow("11", "267");

		assertThatThrownBy(() -> caseAccessPolicy.requireJurisdiction(user, caseRow))
				.isInstanceOf(ValidatorException.class);
	}

	@Test
	void requireJurisdictionAllowsAnyCaseForNationalScope() {
		var user = new CurrentUser(
				UUID.randomUUID(),
				"commander.national.demo",
				AccountType.INTERNAL,
				List.of(RoleCode.COMMANDER),
				List.of(new Jurisdiction("ALL", null, null, null, null)));
		var caseRow = caseRow("11", "267");

		assertThatCode(() -> caseAccessPolicy.requireJurisdiction(user, caseRow)).doesNotThrowAnyException();
	}

	@Test
	void requireJurisdictionAllowsWardScopedCase() {
		var user = new CurrentUser(
				UUID.randomUUID(),
				"commander.ward.demo",
				AccountType.INTERNAL,
				List.of(RoleCode.COMMANDER),
				List.of(new Jurisdiction("WARD", "12", null, "7948", UUID.randomUUID())));
		var caseRow = caseRow("12", "7948");

		assertThatCode(() -> caseAccessPolicy.requireJurisdiction(user, caseRow)).doesNotThrowAnyException();
	}

	@Test
	void requireJurisdictionDeniesOutOfWardCase() {
		var user = new CurrentUser(
				UUID.randomUUID(),
				"commander.ward.demo",
				AccountType.INTERNAL,
				List.of(RoleCode.COMMANDER),
				List.of(new Jurisdiction("WARD", "12", null, "7948", UUID.randomUUID())));
		var caseRow = caseRow("12", "2572");

		assertThatThrownBy(() -> caseAccessPolicy.requireJurisdiction(user, caseRow))
				.isInstanceOf(ValidatorException.class);
	}

	@Test
	void requireCanViewInternalCaseUsesSameJurisdictionRuleAsDetail() {
		var user = provinceCommander();
		var caseRow = caseRow("12", "2572");

		assertThatCode(() -> caseAccessPolicy.requireCanViewInternalCase(user, caseRow))
				.doesNotThrowAnyException();
	}

	@Test
	void requireCanViewInternalCaseDeniesOutOfJurisdiction() {
		var user = provinceCommander();
		var caseRow = caseRow("11", "267");

		assertThatThrownBy(() -> caseAccessPolicy.requireCanViewInternalCase(user, caseRow))
				.isInstanceOf(ValidatorException.class);
	}

	@Test
	void requireCanViewByUnit_allowsReceivingUnitMember() {
		UUID receivingUnitId = UUID.randomUUID();
		var user = new CurrentUser(
				UUID.randomUUID(),
				"officer.receiving",
				AccountType.INTERNAL,
				List.of(RoleCode.DUTY_OFFICER),
				List.of(new Jurisdiction("WARD", "12", null, "7948", receivingUnitId)));
		var caseRow = assignedCaseRow(null, UUID.randomUUID(), receivingUnitId);

		assertThatCode(() -> caseAccessPolicy.requireCanViewByUnit(user, caseRow)).doesNotThrowAnyException();
	}

	@Test
	void requireCaseStaff_allowsPrimaryAssignment() {
		UUID officerId = UUID.randomUUID();
		UUID caseId = UUID.randomUUID();
		var user = new CurrentUser(
				officerId,
				"investigator.demo",
				AccountType.INTERNAL,
				List.of(RoleCode.INVESTIGATOR),
				List.of());
		var caseRow = assignedCaseRow(officerId, UUID.randomUUID(), UUID.randomUUID());
		when(caseAssignmentRepository.isActiveStaff(caseRow.id(), officerId)).thenReturn(true);

		assertThatCode(() -> caseAccessPolicy.requireCaseStaff(user, caseRow)).doesNotThrowAnyException();
	}

	@Test
	void requireCaseStaff_deniesUnitPeerWithoutAssignment() {
		UUID unitId = UUID.randomUUID();
		var user = new CurrentUser(
				UUID.randomUUID(),
				"officer.demo",
				AccountType.INTERNAL,
				List.of(RoleCode.DUTY_OFFICER),
				List.of(new Jurisdiction("WARD", "12", null, "7948", unitId)));
		var caseRow = assignedCaseRow(null, unitId, unitId);
		when(caseAssignmentRepository.isActiveStaff(caseRow.id(), user.id())).thenReturn(false);

		assertThatThrownBy(() -> caseAccessPolicy.requireCaseStaff(user, caseRow))
				.isInstanceOf(ValidatorException.class);
	}

	@Test
	void requireCaseStaff_allowsDirectOfficerAssignment() {
		UUID officerId = UUID.randomUUID();
		var user = new CurrentUser(
				officerId,
				"investigator.demo",
				AccountType.INTERNAL,
				List.of(RoleCode.INVESTIGATOR),
				List.of());
		var caseRow = assignedCaseRow(officerId, UUID.randomUUID(), UUID.randomUUID());
		when(caseAssignmentRepository.isActiveStaff(caseRow.id(), officerId)).thenReturn(true);

		assertThatCode(() -> caseAccessPolicy.requireCaseStaff(user, caseRow)).doesNotThrowAnyException();
	}

	@Test
	void requireCanInitiateTransfer_allowsPrimaryOfficer() {
		UUID officerId = UUID.randomUUID();
		var user = new CurrentUser(
				officerId,
				"officer.demo",
				AccountType.INTERNAL,
				List.of(RoleCode.DUTY_OFFICER),
				List.of());
		var caseRow = assignedCaseRow(officerId, UUID.randomUUID(), UUID.randomUUID());

		assertThatCode(() -> caseAccessPolicy.requireCanInitiateTransfer(user, caseRow))
				.doesNotThrowAnyException();
	}

	@Test
	void requireCanInitiateTransfer_allowsCommanderInJurisdiction() {
		var user = new CurrentUser(
				UUID.randomUUID(),
				"commander.ward.demo",
				AccountType.INTERNAL,
				List.of(RoleCode.COMMANDER),
				List.of(new Jurisdiction("WARD", "12", null, "7948", UUID.randomUUID())));
		var caseRow = assignedCaseRow(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID());

		assertThatCode(() -> caseAccessPolicy.requireCanInitiateTransfer(user, caseRow))
				.doesNotThrowAnyException();
	}

	@Test
	void requireCanInitiateTransfer_deniesCommanderOutsideJurisdiction() {
		var user = new CurrentUser(
				UUID.randomUUID(),
				"commander.ward.demo",
				AccountType.INTERNAL,
				List.of(RoleCode.COMMANDER),
				List.of(new Jurisdiction("WARD", "12", null, "7948", UUID.randomUUID())));
		var caseRow = caseRow("12", "2572");

		assertThatThrownBy(() -> caseAccessPolicy.requireCanInitiateTransfer(user, caseRow))
				.isInstanceOf(ValidatorException.class);
	}

	@Test
	void requireCanInitiateTransfer_deniesNonPrimaryOfficer() {
		var user = new CurrentUser(
				UUID.randomUUID(),
				"officer.demo",
				AccountType.INTERNAL,
				List.of(RoleCode.DUTY_OFFICER),
				List.of(new Jurisdiction("WARD", "12", null, "7948", UUID.randomUUID())));
		var caseRow = assignedCaseRow(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID());

		assertThatThrownBy(() -> caseAccessPolicy.requireCanInitiateTransfer(user, caseRow))
				.isInstanceOf(ValidatorException.class);
	}

	@Test
	void requireCaseStaff_deniesUnitJurisdictionWithoutStaffRow() {
		UUID unitId = UUID.randomUUID();
		var user = new CurrentUser(
				UUID.randomUUID(),
				"officer.demo",
				AccountType.INTERNAL,
				List.of(RoleCode.DUTY_OFFICER),
				List.of(new Jurisdiction("WARD", "12", null, "7948", unitId)));
		var caseRow = assignedCaseRow(null, unitId, unitId);
		when(caseAssignmentRepository.isActiveStaff(caseRow.id(), user.id())).thenReturn(false);

		assertThatThrownBy(() -> caseAccessPolicy.requireCaseStaff(user, caseRow))
				.isInstanceOf(ValidatorException.class);
	}

	private static ReportCaseRow assignedCaseRow(UUID primaryOfficerId, UUID handlingUnitId, UUID receivingUnitId) {
		Instant now = Instant.parse("2026-01-01T00:00:00Z");
		return new ReportCaseRow(
				UUID.randomUUID(),
				"RC-ASSIGN-001",
				UUID.randomUUID(),
				"desc",
				now,
				now,
				InternalCaseStatus.VERIFYING.name(),
				false,
				false,
				false,
				1,
				"MEDIUM",
				"Preliminary",
				null,
				"12",
				"7948",
				"addr",
				handlingUnitId,
				primaryOfficerId,
				receivingUnitId,
				1,
				now);
	}

	private static CurrentUser provinceCommander() {
		return new CurrentUser(
				UUID.randomUUID(),
				"commander.province.demo",
				AccountType.INTERNAL,
				List.of(RoleCode.COMMANDER),
				List.of(new Jurisdiction("PROVINCE", "12", null, null, UUID.randomUUID())));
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
				InternalCaseStatus.NEW.name(),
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
