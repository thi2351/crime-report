package com.crime_report.modules.auth.docEntities.repository;

import com.crime_report.modules.auth.docEntities.OfficerJurisdictionEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface OfficerJurisdictionJpaRepository extends JpaRepository<OfficerJurisdictionEntity, UUID> {

	List<OfficerJurisdictionEntity> findByUserId(UUID userId);
}
