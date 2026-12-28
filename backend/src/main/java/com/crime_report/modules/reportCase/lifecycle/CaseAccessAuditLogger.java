package com.crime_report.modules.reportCase.lifecycle;

import com.crime_report.modules.auth.domain.CurrentUser;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import java.util.UUID;

@Component
public class CaseAccessAuditLogger {

	private static final Logger log = LoggerFactory.getLogger(CaseAccessAuditLogger.class);

	public void logInternalDetailAccess(CurrentUser user, UUID caseId, String caseCode) {
		log.info(
				"case_access_audit action=internal_detail_view caseId={} caseCode={} userId={} username={}",
				caseId,
				caseCode,
				user.id(),
				user.username());
	}

	public void logInternalEvidenceContentAccess(CurrentUser user, UUID caseId, UUID evidenceId, String caseCode) {
		log.info(
				"case_access_audit action=internal_evidence_content_view caseId={} caseCode={} evidenceId={} userId={} username={}",
				caseId,
				caseCode,
				evidenceId,
				user.id(),
				user.username());
	}
}
