package com.crime_report.modules.reportCase.lifecycle;

import com.crime_report.modules.auth.docentities.repository.UserJpaRepository;
import com.crime_report.modules.auth.domain.AccountType;
import com.crime_report.shared.exception.Errors;
import com.crime_report.shared.exception.ReportCaseErrors;
import org.springframework.stereotype.Component;
import java.util.UUID;

@Component
public class CaseStaffTargetValidator {

	private final UserJpaRepository userRepository;

	public CaseStaffTargetValidator(UserJpaRepository userRepository) {
		this.userRepository = userRepository;
	}

	public void requireActiveInternalUser(UUID userId) {
		var user = userRepository.findById(userId).orElse(null);
		if (user == null || !user.isActive()) {
			throw Errors.badRequest(ReportCaseErrors.STAFF_USER_NOT_FOUND);
		}
		if (!AccountType.INTERNAL.value().equals(user.getAccountType())) {
			throw Errors.badRequest(ReportCaseErrors.STAFF_USER_NOT_INTERNAL);
		}
	}
}
