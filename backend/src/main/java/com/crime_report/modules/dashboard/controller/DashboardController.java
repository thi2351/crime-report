package com.crime_report.modules.dashboard.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * HTTP gate: {@code SecurityConfig} requires role {@code COMMANDER} for {@code /api/internal/dashboard/**}.
 * No handler-level {@code @PreAuthorize} yet (stub endpoints).
 */
@RestController
@RequestMapping("/api/internal/dashboard")
public class DashboardController {

	@GetMapping("/cases-summary")
	public String casesSummary() {
		return "TODO: dashboard summary";
	}

	@GetMapping("/heatmap")
	public String heatmap() {
		return "TODO: heatmap data";
	}
}
