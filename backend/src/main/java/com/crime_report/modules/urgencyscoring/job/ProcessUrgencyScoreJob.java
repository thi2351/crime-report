package com.crime_report.modules.urgencyscoring.job;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * Deferred background worker for re-scoring open report cases when admin changes
 * criteria weights, category mappings, or level thresholds.
 *
 * <p><strong>Planned scope (not implemented):</strong>
 * <ol>
 *   <li>Load the case by {@code caseId} from {@code report_cases}</li>
 *   <li>Re-read the active criteria catalog, per-category enablement, and level thresholds</li>
 *   <li>Re-run {@code RuleBasedUrgencyScorer.calculate(...)} against stored {@code urgency_answers} JSON</li>
 *   <li>Update {@code urgency_score} and {@code urgency_level} snapshot on open / non-terminal cases only</li>
 * </ol>
 *
 * <p><strong>Out of scope for initial implementation:</strong> scheduler wiring, idempotency
 * guarantees, audit trail for score changes, citizen or officer notifications.
 *
 * @see com.crime_report.modules.urgencyscoring.domain.RuleBasedUrgencyScorer
 */
@Component
@Profile("worker")
public class ProcessUrgencyScoreJob {

	/**
	 * Re-score entry point — stub until worker profile and job queue are wired.
	 *
	 * @param caseId report case to re-evaluate
	 */
	public void run(UUID caseId) {
		// Deferred: see class Javadoc for planned implementation steps.
	}
}
