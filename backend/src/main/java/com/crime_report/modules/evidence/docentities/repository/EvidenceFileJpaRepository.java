package com.crime_report.modules.evidence.docentities.repository;

import com.crime_report.modules.evidence.docentities.EvidenceFileEntity;
import com.crime_report.modules.evidence.domain.EvidenceUploadStatus;
import com.crime_report.shared.exception.Errors;
import com.crime_report.shared.exception.EvidenceErrors;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface EvidenceFileJpaRepository extends JpaRepository<EvidenceFileEntity, UUID> {

	Optional<EvidenceFileEntity> findByFriendlyEvidenceId(String friendlyEvidenceId);

	default EvidenceFileEntity requireByFriendlyEvidenceId(String friendlyEvidenceId) {
		return findByFriendlyEvidenceId(friendlyEvidenceId)
				.orElseThrow(() -> Errors.notFound(EvidenceErrors.EVIDENCE_NOT_FOUND));
	}

	List<EvidenceFileEntity> findByCaseIdAndUploadStatus(UUID caseId, EvidenceUploadStatus uploadStatus);

	List<EvidenceFileEntity> findByCaseId(UUID caseId);

	List<EvidenceFileEntity> findByCaseIdAndVisibleToCitizenTrue(UUID caseId);

	@Query("""
			SELECT e.caseId AS caseId, e.uploadStatus AS uploadStatus, COUNT(e) AS total
			FROM EvidenceFileEntity e
			WHERE e.caseId IN :caseIds
			GROUP BY e.caseId, e.uploadStatus
			""")
	List<EvidenceStatusCount> countGroupedByCaseAndStatus(@Param("caseIds") Collection<UUID> caseIds);
}
