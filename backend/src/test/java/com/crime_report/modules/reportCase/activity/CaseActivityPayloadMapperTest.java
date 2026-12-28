package com.crime_report.modules.reportCase.activity;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class CaseActivityPayloadMapperTest {

	@Test
	void storedEventJsonRoundTrips() {
		String stored = "{\"fromUnitId\":\"aaa\",\"reason\":\"Wrong ward\"}";

		Map<String, Object> parsed = CaseActivityPayloadMapper.parsePayload(stored);
		assertThat(parsed).containsEntry("fromUnitId", "aaa").containsEntry("reason", "Wrong ward");

		String rewritten = CaseActivityPayloadMapper.toJson(parsed);
		assertThat(CaseActivityPayloadMapper.parsePayload(rewritten))
				.containsEntry("fromUnitId", "aaa")
				.containsEntry("reason", "Wrong ward");
	}
}
