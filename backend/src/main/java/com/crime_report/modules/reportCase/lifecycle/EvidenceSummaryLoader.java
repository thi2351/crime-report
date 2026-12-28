package com.crime_report.modules.reportCase.lifecycle;

import com.crime_report.modules.evidence.docentities.repository.EvidenceFileJpaRepository;
import com.crime_report.modules.evidence.domain.EvidenceUploadStatus;
import com.crime_report.modules.reportCase.lifecycle.EvidenceSummaryResponse;
import org.springframework.stereotype.Service;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class EvidenceSummaryLoader {

	public static final EvidenceSummaryResponse EMPTY = new EvidenceSummaryResponse(0, 0, 0, 0);

	private final EvidenceFileJpaRepository evidenceRepository;

	public EvidenceSummaryLoader(EvidenceFileJpaRepository evidenceRepository) {
		this.evidenceRepository = evidenceRepository;
	}

	public EvidenceSummaryResponse loadForCaseId(UUID caseId) {
		return loadForCaseIds(List.of(caseId)).getOrDefault(caseId, EMPTY);
	}

	public Map<UUID, EvidenceSummaryResponse> loadForCaseIds(List<UUID> caseIds) {
		if (caseIds.isEmpty()) {
			return Map.of();
		}
		Map<UUID, MutableSummary> summaries = new HashMap<>();
		for (UUID caseId : caseIds) {
			summaries.put(caseId, new MutableSummary());
		}
		for (var row : evidenceRepository.countGroupedByCaseAndStatus(caseIds)) {
			MutableSummary summary = summaries.get(row.getCaseId());
			if (summary == null) {
				continue;
			}
			summary.add(row.getUploadStatus(), row.getTotal());
		}
		Map<UUID, EvidenceSummaryResponse> result = new HashMap<>(caseIds.size());
		for (var entry : summaries.entrySet()) {
			result.put(entry.getKey(), entry.getValue().toResponse());
		}
		return result;
	}

	private static final class MutableSummary {
		private int total;
		private int pendingUpload;
		private int uploaded;
		private int expired;

		void add(EvidenceUploadStatus status, long count) {
			int value = Math.toIntExact(count);
			total += value;
			switch (status) {
				case PendingUpload -> pendingUpload += value;
				case Uploaded -> uploaded += value;
				case Expired, Deleted -> expired += value;
			}
		}

		EvidenceSummaryResponse toResponse() {
			return new EvidenceSummaryResponse(total, pendingUpload, uploaded, expired);
		}
	}
}
