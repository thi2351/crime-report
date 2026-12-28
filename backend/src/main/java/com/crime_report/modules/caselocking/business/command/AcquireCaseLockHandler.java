package com.crime_report.modules.caselocking.business.command;

import com.crime_report.modules.auth.docentities.UserEntity;
import com.crime_report.modules.auth.docentities.repository.UserJpaRepository;
import com.crime_report.modules.auth.service.CurrentUserService;
import com.crime_report.modules.caselocking.service.CaseLockService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;

import java.util.UUID;

@Service
public class AcquireCaseLockHandler {

	private final CaseLockService lockService;
	private final UserJpaRepository userRepository;
	private final CurrentUserService currentUserService;

	public AcquireCaseLockHandler(
			CaseLockService lockService,
			UserJpaRepository userRepository,
			CurrentUserService currentUserService) {
		this.lockService = lockService;
		this.userRepository = userRepository;
		this.currentUserService = currentUserService;
	}

	@PreAuthorize("hasAuthority('case_lock:acquire')")
	public AcquireCaseLockResult handle(AcquireCaseLockCommand command) {
		return lockService.tryAcquire(command.caseId(), currentUserService.requireCurrentUser().id());
	}

	public String resolveOfficerName(UUID officerId) {
		return userRepository.findById(officerId)
				.map(UserEntity::getFullName)
				.filter(name -> name != null && !name.isBlank())
				.orElseGet(() -> userRepository.findUsernameById(officerId).orElse(null));
	}
}
