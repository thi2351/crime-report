package com.crime_report.modules.auth.service;

import com.crime_report.shared.exception.ReportCaseErrors;

import com.crime_report.modules.auth.docEntities.repository.UserJpaRepository;
import com.crime_report.modules.auth.domain.AccountType;
import com.crime_report.modules.auth.domain.CitizenContactProfile;
import com.crime_report.shared.exception.Errors;
import org.springframework.stereotype.Service;

import java.util.UUID;

@Service
public class CitizenProfileService {

	private final UserJpaRepository userRepository;

	public CitizenProfileService(UserJpaRepository userRepository) {
		this.userRepository = userRepository;
	}

	public CitizenContactProfile requireContactProfile(UUID userId) {
		var user = userRepository.findById(userId).orElseThrow(Errors::userNotFound);
		if (!AccountType.CITIZEN.value().equals(user.getAccountType())) {
			throw Errors.forbidden(ReportCaseErrors.JURISDICTION_DENIED);
		}
		if (isBlank(user.getFullName()) || isBlank(user.getPhoneNumber())) {
			throw Errors.badRequest(ReportCaseErrors.CITIZEN_PROFILE_INCOMPLETE);
		}
		return new CitizenContactProfile(
				user.getFullName(),
				user.getPhoneNumber(),
				user.getEmail(),
				user.getAddress());
	}

	private static boolean isBlank(String value) {
		return value == null || value.isBlank();
	}
}
