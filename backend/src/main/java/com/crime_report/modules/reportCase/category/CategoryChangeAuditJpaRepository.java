package com.crime_report.modules.reportCase.category;

import com.crime_report.modules.reportCase.category.CategoryChangeAuditEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.UUID;

public interface CategoryChangeAuditJpaRepository extends JpaRepository<CategoryChangeAuditEntity, UUID> {
	List<CategoryChangeAuditEntity> findByCategoryId(UUID categoryId);
}
