package com.crime_report.modules.anonymity.docEntities.repository;

import com.crime_report.modules.anonymity.docEntities.ReporterIdentityEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface ReporterIdentityJpaRepository extends JpaRepository<ReporterIdentityEntity, UUID> {
}
