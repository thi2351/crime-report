package com.crime_report.modules.reportCase.service;

import java.util.List;

import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import com.crime_report.modules.auth.domain.Jurisdiction;
import com.crime_report.modules.auth.service.JurisdictionMatcher;

public record LiveNotificationSession(
		String sessionId,
		SseEmitter emitter,
		boolean scopeAll,
		List<Jurisdiction> jurisdictions) {

	public boolean isInterestedIn(String provinceCode, String wardCode) {
		if (scopeAll) {
			return true;
		}
		return jurisdictions.stream()
				.anyMatch(jurisdiction -> JurisdictionMatcher.matches(jurisdiction, provinceCode, wardCode));
	}
}
