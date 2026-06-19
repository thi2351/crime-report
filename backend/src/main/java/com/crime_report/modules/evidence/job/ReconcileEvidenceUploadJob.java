package com.crime_report.modules.evidence.job;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

@Component
@Profile("worker")
public class ReconcileEvidenceUploadJob {

	public void run() {
		// TODO: expire PendingUpload past TTL; auto-confirm if object exists in MinIO
	}
}
