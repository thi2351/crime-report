package com.crime_report.modules.reportCase.docEntities.repository;

import com.crime_report.modules.reportCase.docEntities.CategoryChangeAuditEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface CategoryChangeAuditJpaRepository extends JpaRepository<CategoryChangeAuditEntity, UUID> {
	List<CategoryChangeAuditEntity> findByCategoryId(UUID categoryId);
}
