package com.crime_report.modules.auth.docentities.repository;

import com.crime_report.modules.auth.docentities.RoleEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface RoleJpaRepository extends JpaRepository<RoleEntity, UUID> {

	Optional<RoleEntity> findByCode(String code);
}
