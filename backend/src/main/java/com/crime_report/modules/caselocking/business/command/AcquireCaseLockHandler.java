package com.crime_report.modules.caselocking.business.command;

import com.crime_report.modules.auth.docentities.UserEntity;
import com.crime_report.modules.auth.docentities.repository.UserJpaRepository;
import com.crime_report.modules.auth.service.CurrentUserService;
import com.crime_report.modules.caselocking.service.CaseLockService;
import com.crime_report.modules.reportCase.lifecycle.CaseAccessPolicy;
import com.crime_report.modules.reportCase.lifecycle.ReportCaseJdbcRepository;
import org.springframework.stereotype.Service;

import java.util.UUID;

@Service
public class AcquireCaseLockHandler {

	private final CaseLockService lockService;
	private final UserJpaRepository userRepository;
	private final CurrentUserService currentUserService;
	private final ReportCaseJdbcRepository reportCaseRepository;
	private final CaseAccessPolicy caseAccessPolicy;

	public AcquireCaseLockHandler(
			CaseLockService lockService,
			UserJpaRepository userRepository,
			CurrentUserService currentUserService,
			ReportCaseJdbcRepository reportCaseRepository,
			CaseAccessPolicy caseAccessPolicy) {
		this.lockService = lockService;
		this.userRepository = userRepository;
		this.currentUserService = currentUserService;
		this.reportCaseRepository = reportCaseRepository;
		this.caseAccessPolicy = caseAccessPolicy;
	}

	public AcquireCaseLockResult handle(AcquireCaseLockCommand command) {
		var user = currentUserService.requireCurrentUser();
		var caseRow = reportCaseRepository.requireById(command.caseId());
		caseAccessPolicy.requireCanViewInternalCase(user, caseRow);
		return lockService.tryAcquire(command.caseId(), user.id());
	}

	public String resolveOfficerName(UUID officerId) {
		return userRepository.findById(officerId)
				.map(UserEntity::getFullName)
				.filter(name -> name != null && !name.isBlank())
				.orElseGet(() -> userRepository.findUsernameById(officerId).orElse(null));
	}
}
