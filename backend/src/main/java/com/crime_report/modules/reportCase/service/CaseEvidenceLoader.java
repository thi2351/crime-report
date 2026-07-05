package com.crime_report.modules.reportCase.service;

import com.crime_report.shared.exception.EvidenceErrors;

import com.crime_report.modules.evidence.docEntities.EvidenceFileEntity;
import com.crime_report.modules.evidence.docEntities.repository.EvidenceFileJpaRepository;
import com.crime_report.shared.exception.Errors;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;

@Service
public class CaseEvidenceLoader {

	private final EvidenceFileJpaRepository evidenceRepository;

	public CaseEvidenceLoader(EvidenceFileJpaRepository evidenceRepository) {
		this.evidenceRepository = evidenceRepository;
	}

	public List<EvidenceFileEntity> loadForCase(UUID caseId) {
		try {
			return evidenceRepository.findByCaseId(caseId);
		} catch (DataAccessException ex) {
			throw Errors.serviceUnavailable(EvidenceErrors.EVIDENCE_METADATA_UNAVAILABLE);
		}
	}

	public List<EvidenceFileEntity> loadVisibleToCitizenForCase(UUID caseId) {
		try {
			return evidenceRepository.findByCaseIdAndVisibleToCitizenTrue(caseId);
		} catch (DataAccessException ex) {
			throw Errors.serviceUnavailable(EvidenceErrors.EVIDENCE_METADATA_UNAVAILABLE);
		}
	}
}
