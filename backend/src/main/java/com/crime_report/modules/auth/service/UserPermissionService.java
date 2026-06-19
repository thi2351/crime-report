package com.crime_report.modules.auth.service;

import com.crime_report.modules.auth.docEntities.repository.PermissionJpaRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class UserPermissionService {

	private final PermissionJpaRepository permissionRepository;

	public UserPermissionService(PermissionJpaRepository permissionRepository) {
		this.permissionRepository = permissionRepository;
	}

	@Transactional(readOnly = true)
	public List<String> resolvePermissionCodes(UUID userId) {
		return permissionRepository.findCodesByUserId(userId);
	}
}
