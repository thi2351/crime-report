package com.crime_report.modules.reportCase.docEntities.repository;

import com.crime_report.modules.reportCase.docEntities.ReporterIdentityAccessLogEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface ReporterIdentityAccessLogJpaRepository
		extends JpaRepository<ReporterIdentityAccessLogEntity, UUID> {

	List<ReporterIdentityAccessLogEntity> findByCaseId(UUID caseId);
}
