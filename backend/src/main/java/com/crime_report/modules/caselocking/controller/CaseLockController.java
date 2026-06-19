package com.crime_report.modules.caselocking.controller;

import com.crime_report.modules.caselocking.business.command.AcquireCaseLockCommand;
import com.crime_report.modules.caselocking.business.command.AcquireCaseLockHandler;
import com.crime_report.modules.caselocking.business.command.AcquireCaseLockResult;
import com.crime_report.modules.caselocking.business.command.HeartbeatCaseLockCommand;
import com.crime_report.modules.caselocking.business.command.HeartbeatCaseLockHandler;
import com.crime_report.modules.caselocking.business.command.ReleaseCaseLockCommand;
import com.crime_report.modules.caselocking.business.command.ReleaseCaseLockHandler;
import com.crime_report.modules.caselocking.webmodels.LockOfficerRequest;
import com.crime_report.modules.caselocking.webmodels.LockTokenRequest;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/**
 * HTTP gate: {@code SecurityConfig} requires internal roles for {@code /api/internal/**}.
 * No handler-level {@code @PreAuthorize} yet.
 */
@RestController
@RequestMapping("/api/internal/report-cases/{caseId}/lock")
public class CaseLockController {

	private final AcquireCaseLockHandler acquireHandler;
	private final HeartbeatCaseLockHandler heartbeatHandler;
	private final ReleaseCaseLockHandler releaseHandler;

	public CaseLockController(
			AcquireCaseLockHandler acquireHandler,
			HeartbeatCaseLockHandler heartbeatHandler,
			ReleaseCaseLockHandler releaseHandler) {
		this.acquireHandler = acquireHandler;
		this.heartbeatHandler = heartbeatHandler;
		this.releaseHandler = releaseHandler;
	}

	@PostMapping
	public AcquireCaseLockResult acquire(@PathVariable UUID caseId, @RequestBody LockOfficerRequest request) {
		return acquireHandler.handle(new AcquireCaseLockCommand(caseId, request.officerId()));
	}

	@PostMapping("/heartbeat")
	public void heartbeat(@PathVariable UUID caseId, @RequestBody LockTokenRequest request) {
		heartbeatHandler.handle(new HeartbeatCaseLockCommand(caseId, request.officerId(), request.lockToken()));
	}

	@DeleteMapping
	public void release(@PathVariable UUID caseId, @RequestBody LockTokenRequest request) {
		releaseHandler.handle(new ReleaseCaseLockCommand(caseId, request.officerId(), request.lockToken()));
	}
}
