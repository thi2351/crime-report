package com.crime_report.modules.caselocking.business.command;

import com.crime_report.modules.auth.docEntities.UserEntity;
import com.crime_report.modules.auth.docEntities.repository.UserJpaRepository;
import com.crime_report.modules.caselocking.service.CaseLockService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;

import java.util.UUID;

@Service
public class AcquireCaseLockHandler {

	private final CaseLockService lockService;
	private final UserJpaRepository userRepository;

	public AcquireCaseLockHandler(CaseLockService lockService, UserJpaRepository userRepository) {
		this.lockService = lockService;
		this.userRepository = userRepository;
	}

	@PreAuthorize("hasAuthority('case_lock:acquire')")
	public AcquireCaseLockResult handle(AcquireCaseLockCommand command) {
		return lockService.tryAcquire(command.caseId(), command.officerId());
	}

	public String resolveOfficerName(UUID officerId) {
		return userRepository.findById(officerId)
				.map(UserEntity::getFullName)
				.filter(name -> name != null && !name.isBlank())
				.orElseGet(() -> userRepository.findUsernameById(officerId).orElse(null));
	}
}
