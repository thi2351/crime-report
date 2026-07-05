package com.crime_report.modules.reportCase.business.command;

import com.crime_report.shared.exception.ReportCaseErrors;

import java.util.UUID;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;

import com.crime_report.modules.anonymity.docEntities.repository.ReporterIdentityJpaRepository;
import com.crime_report.modules.anonymity.service.ReporterIdentityEncryptor;
import com.crime_report.modules.auth.domain.CitizenContactProfile;
import com.crime_report.modules.auth.service.CaseAccessPolicy;
import com.crime_report.modules.auth.service.CitizenProfileService;
import com.crime_report.modules.auth.service.CurrentUserService;
import com.crime_report.modules.reportCase.docEntities.repository.ReportCaseJdbcRepository;
import com.crime_report.modules.reportCase.service.ReporterIdentityAccessLogWriter;
import com.crime_report.shared.exception.Errors;
import com.crime_report.shared.exception.ValidatorException;

/**
 * Authorized, audited decrypt of a case's reporter identity (FR-19, NFR-2). Resolves the encrypted
 * {@code user_id} reference back to the citizen account and returns the account's <em>current</em>
 * contact. Every attempt — success or jurisdiction denial — writes a {@code reporter_identity_access_log}
 * row via {@link ReporterIdentityAccessLogWriter} (REQUIRES_NEW, so DENIED rows survive the rethrow).
 *
 * <p>The coarse {@code reporter_identity:decrypt} authority is enforced by {@link PreAuthorize}; a
 * caller lacking it is rejected by method security before this body runs (not table-audited in MVP).
 */
@Service
public class DecryptReporterIdentityHandler {

	private final CurrentUserService currentUserService;
	private final ReportCaseJdbcRepository reportCaseRepository;
	private final CaseAccessPolicy caseAccessPolicy;
	private final ReporterIdentityJpaRepository reporterIdentityRepository;
	private final ReporterIdentityEncryptor encryptor;
	private final CitizenProfileService citizenProfileService;
	private final ReporterIdentityAccessLogWriter accessLogWriter;

	public DecryptReporterIdentityHandler(
			CurrentUserService currentUserService,
			ReportCaseJdbcRepository reportCaseRepository,
			CaseAccessPolicy caseAccessPolicy,
			ReporterIdentityJpaRepository reporterIdentityRepository,
			ReporterIdentityEncryptor encryptor,
			CitizenProfileService citizenProfileService,
			ReporterIdentityAccessLogWriter accessLogWriter) {
		this.currentUserService = currentUserService;
		this.reportCaseRepository = reportCaseRepository;
		this.caseAccessPolicy = caseAccessPolicy;
		this.reporterIdentityRepository = reporterIdentityRepository;
		this.encryptor = encryptor;
		this.citizenProfileService = citizenProfileService;
		this.accessLogWriter = accessLogWriter;
	}

	@PreAuthorize("hasAuthority('reporter_identity:decrypt')")
	public CitizenContactProfile handle(DecryptReporterIdentityCommand command) {
		var actor = currentUserService.requireCurrentUser();
		var caseRow = reportCaseRepository.requireDetailById(command.caseId()).reportCase();

		// Per-case authorization; a jurisdiction denial is audited (DENIED) then rethrown.
		try {
			caseAccessPolicy.requireJurisdiction(actor, caseRow);
		} catch (ValidatorException denied) {
			accessLogWriter.write(command.caseId(), null, actor.id(),
					ReporterIdentityAccessLogWriter.OUTCOME_DENIED, command.reason(), command.clientIp());
			throw denied;
		}

		UUID reporterIdentityId = reportCaseRepository.findReporterIdentityIdByCaseId(command.caseId())
				.orElseThrow(() -> Errors.notFound(ReportCaseErrors.REPORTER_IDENTITY_NOT_FOUND));
		var identity = reporterIdentityRepository.findById(reporterIdentityId)
				.orElseThrow(() -> Errors.notFound(ReportCaseErrors.REPORTER_IDENTITY_NOT_FOUND));

		UUID reporterUserId = UUID.fromString(
				encryptor.decrypt(identity.getEncryptedUserId(), identity.getEncryptionKeyId()));
		CitizenContactProfile contact = citizenProfileService.requireContactProfile(reporterUserId);

		accessLogWriter.write(command.caseId(), reporterIdentityId, actor.id(),
				ReporterIdentityAccessLogWriter.OUTCOME_SUCCESS, command.reason(), command.clientIp());
		return contact;
	}
}
