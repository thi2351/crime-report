package com.crime_report.modules.auth.docEntities.repository;

import com.crime_report.modules.auth.docEntities.PermissionEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface PermissionJpaRepository extends JpaRepository<PermissionEntity, UUID> {

	@Query(
			value = """
			SELECT DISTINCT p.code
			FROM permissions p
			INNER JOIN role_permissions rp ON rp.permission_id = p.id
			INNER JOIN user_roles ur ON ur.role_id = rp.role_id
			WHERE ur.user_id = :userId
			ORDER BY p.code
			""",
			nativeQuery = true)
	List<String> findCodesByUserId(@Param("userId") UUID userId);
}
