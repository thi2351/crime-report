package com.crime_report.modules.caselocking.controller;

import com.crime_report.modules.caselocking.business.command.AcquireCaseLockCommand;
import com.crime_report.modules.caselocking.business.command.AcquireCaseLockHandler;
import com.crime_report.modules.caselocking.business.command.HeartbeatCaseLockCommand;
import com.crime_report.modules.caselocking.business.command.HeartbeatCaseLockHandler;
import com.crime_report.modules.caselocking.business.command.ReleaseCaseLockBeaconCommand;
import com.crime_report.modules.caselocking.business.command.ReleaseCaseLockCommand;
import com.crime_report.modules.caselocking.business.command.ReleaseCaseLockHandler;
import com.crime_report.modules.caselocking.business.query.GetCaseLockStatusQuery;
import com.crime_report.modules.caselocking.business.query.GetCaseLockStatusQueryHandler;
import com.crime_report.modules.caselocking.webmodels.CaseLockAcquireSuccessResponse;
import com.crime_report.modules.caselocking.webmodels.CaseLockConflictResponse;
import com.crime_report.modules.caselocking.webmodels.CaseLockStatusResponse;
import com.crime_report.modules.caselocking.webmodels.LockReleaseBeaconRequest;
import com.crime_report.modules.caselocking.webmodels.LockTokenRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/internal/report-cases/{caseId}/lock")
public class CaseLockController {

	private final AcquireCaseLockHandler acquireHandler;
	private final GetCaseLockStatusQueryHandler statusHandler;
	private final HeartbeatCaseLockHandler heartbeatHandler;
	private final ReleaseCaseLockHandler releaseHandler;

	public CaseLockController(
			AcquireCaseLockHandler acquireHandler,
			GetCaseLockStatusQueryHandler statusHandler,
			HeartbeatCaseLockHandler heartbeatHandler,
			ReleaseCaseLockHandler releaseHandler) {
		this.acquireHandler = acquireHandler;
		this.statusHandler = statusHandler;
		this.heartbeatHandler = heartbeatHandler;
		this.releaseHandler = releaseHandler;
	}

	@PreAuthorize("hasAuthority('case_lock:acquire')")
	@GetMapping
	public CaseLockStatusResponse status(@PathVariable UUID caseId) {
		return statusHandler.handle(new GetCaseLockStatusQuery(caseId));
	}

	@PreAuthorize("hasAuthority('case_lock:acquire')")
	@PostMapping
	public ResponseEntity<?> acquire(@PathVariable UUID caseId) {
		var result = acquireHandler.handle(new AcquireCaseLockCommand(caseId));
		if (result.acquired()) {
			return ResponseEntity.ok(new CaseLockAcquireSuccessResponse(
					true,
					result.lockToken(),
					result.lockedByOfficerId()));
		}
		String officerName = result.lockedByOfficerId() != null
				? acquireHandler.resolveOfficerName(result.lockedByOfficerId())
				: null;
		return ResponseEntity.status(HttpStatus.LOCKED).body(new CaseLockConflictResponse(
				false,
				result.lockedByOfficerId(),
				officerName,
				result.expiresAt()));
	}

	@PreAuthorize("hasAuthority('case_lock:acquire')")
	@PostMapping("/heartbeat")
	public void heartbeat(@PathVariable UUID caseId, @RequestBody LockTokenRequest request) {
		heartbeatHandler.handle(new HeartbeatCaseLockCommand(caseId, request.lockToken()));
	}

	@PreAuthorize("hasAuthority('case_lock:acquire')")
	@DeleteMapping
	public void release(@PathVariable UUID caseId, @RequestBody LockTokenRequest request) {
		releaseHandler.handle(new ReleaseCaseLockCommand(caseId, request.lockToken()));
	}

	/** Unauthenticated (see SecurityConfig) — sendBeacon can't send an Authorization header, so lockToken is the credential. */
	@PostMapping("/release-beacon")
	public void releaseBeacon(@PathVariable UUID caseId, @RequestBody LockReleaseBeaconRequest request) {
		releaseHandler.handleBeacon(new ReleaseCaseLockBeaconCommand(caseId, request.officerId(), request.lockToken()));
	}
}
