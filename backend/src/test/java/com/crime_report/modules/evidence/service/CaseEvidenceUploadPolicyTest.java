package com.crime_report.modules.evidence.service;

import com.crime_report.modules.auth.domain.CurrentUser;
import com.crime_report.modules.auth.domain.RoleCode;
import com.crime_report.modules.auth.service.CaseAccessPolicy;
import com.crime_report.modules.reportCase.docEntities.repository.ReportCaseJdbcRepository;
import com.crime_report.modules.reportCase.domain.InternalCaseStatus;
import com.crime_report.shared.exception.EvidenceErrors;
import com.crime_report.shared.exception.ValidatorException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CaseEvidenceUploadPolicyTest {

	@Mock
	private ReportCaseJdbcRepository reportCaseRepository;

	@Mock
	private CaseAccessPolicy caseAccessPolicy;

	@Mock
	private CurrentUser user;

	private CaseEvidenceUploadPolicy policy;

	@BeforeEach
	void setUp() {
		policy = new CaseEvidenceUploadPolicy(reportCaseRepository, caseAccessPolicy);
	}

	@Test
	void requireCitizenUploadCase_rejectsClosedCase() {
		UUID caseId = UUID.randomUUID();
		doNothing().when(caseAccessPolicy).requireCaseOwner(user, caseId);
		when(reportCaseRepository.requireById(caseId))
				.thenReturn(EvidenceTestFixtures.caseRow(caseId, InternalCaseStatus.RESOLVED));

		assertThatThrownBy(() -> policy.requireCitizenUploadCase(user, caseId))
				.isInstanceOf(ValidatorException.class);
	}

	@Test
	void requireInitiator_rejectsMismatchedUser() {
		when(user.id()).thenReturn(UUID.randomUUID());

		assertThatThrownBy(() -> policy.requireInitiator(user, UUID.randomUUID()))
				.isInstanceOf(ValidatorException.class);
	}

	@Test
	void requireInitiator_acceptsMatchingUser() {
		UUID userId = UUID.randomUUID();
		when(user.id()).thenReturn(userId);

		assertThatCode(() -> policy.requireInitiator(user, userId)).doesNotThrowAnyException();
	}

	@Test
	void requireInternalUploadCase_allowsInvestigationPhase() {
		UUID caseId = UUID.randomUUID();
		UUID unitId = UUID.randomUUID();
		var caseRow = EvidenceTestFixtures.assignedCase(
				caseId, InternalCaseStatus.TRANSFERRED_TO_INVESTIGATION, unitId, UUID.randomUUID());
		when(user.hasRole(RoleCode.DUTY_OFFICER)).thenReturn(true);
		when(reportCaseRepository.requireById(caseId)).thenReturn(caseRow);
		doNothing().when(caseAccessPolicy).requireCanViewByUnit(user, caseRow);
		doNothing().when(caseAccessPolicy).requireCaseStaff(user, caseRow);

		assertThatCode(() -> policy.requireInternalUploadCase(user, caseId)).doesNotThrowAnyException();
	}

	@Test
	void requireInternalUploadCase_rejectsNewStatus() {
		UUID caseId = UUID.randomUUID();
		UUID unitId = UUID.randomUUID();
		var caseRow = EvidenceTestFixtures.assignedCase(caseId, InternalCaseStatus.NEW, unitId, UUID.randomUUID());
		when(user.hasRole(RoleCode.DUTY_OFFICER)).thenReturn(true);
		when(reportCaseRepository.requireById(caseId)).thenReturn(caseRow);
		doNothing().when(caseAccessPolicy).requireCanViewByUnit(user, caseRow);
		doNothing().when(caseAccessPolicy).requireCaseStaff(user, caseRow);

		assertThatThrownBy(() -> policy.requireInternalUploadCase(user, caseId))
				.isInstanceOf(ValidatorException.class)
				.satisfies(ex -> assertThat(((ValidatorException) ex).getErrors())
						.contains(EvidenceErrors.CASE_NOT_IN_EVIDENCE_UPLOAD_PHASE));
	}
}
