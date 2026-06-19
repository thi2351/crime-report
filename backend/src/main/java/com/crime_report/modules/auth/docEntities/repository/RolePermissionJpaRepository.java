package com.crime_report.modules.auth.docEntities.repository;

import com.crime_report.modules.auth.docEntities.RolePermissionEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RolePermissionJpaRepository
		extends JpaRepository<RolePermissionEntity, RolePermissionEntity.RolePermissionId> {
}
