package com.crime_report.modules.reportCase.docEntities.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import com.crime_report.modules.reportCase.docEntities.CrimeCategoryEntity;

public interface CrimeCategoryJpaRepository extends JpaRepository<CrimeCategoryEntity, UUID> {
	Optional<CrimeCategoryEntity> findByCode(String code);

	boolean existsByCode(String code);

	List<CrimeCategoryEntity> findAllByDeletedAtIsNull();
}
