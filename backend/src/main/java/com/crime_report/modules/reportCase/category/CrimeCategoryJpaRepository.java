package com.crime_report.modules.reportCase.category;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import com.crime_report.modules.reportCase.category.CrimeCategoryEntity;

public interface CrimeCategoryJpaRepository extends JpaRepository<CrimeCategoryEntity, UUID> {
	Optional<CrimeCategoryEntity> findByCode(String code);

	boolean existsByCode(String code);

	List<CrimeCategoryEntity> findAllByDeletedAtIsNull();
}
