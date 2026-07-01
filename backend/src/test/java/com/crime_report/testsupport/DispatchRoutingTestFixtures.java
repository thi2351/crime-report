package com.crime_report.testsupport;

import com.crime_report.testsupport.UrgencyTestFixtures;

import com.crime_report.modules.anonymity.service.StubSubjectLookupKeyDeriver;
import com.crime_report.modules.auth.business.command.RegisterCitizenHandler;
import com.crime_report.modules.auth.config.JwtAuthenticationConverter;
import com.crime_report.modules.auth.service.JwtTokenService;
import com.crime_report.modules.reportCase.business.command.SubmitReportCaseCommand;
import com.crime_report.modules.reportCase.business.command.SubmitReportCaseHandler;
import org.springframework.security.oauth2.jwt.JwtDecoder;

import java.util.List;
import java.util.UUID;

/** Shared citizen submit helpers for dispatch / unit-queue routing integration tests. */
public final class DispatchRoutingTestFixtures {

	private DispatchRoutingTestFixtures() {
	}

	public static UUID submitCaseForWard7948(
			RegisterCitizenHandler registerHandler,
			SubmitReportCaseHandler submitHandler,
			JwtDecoder jwtDecoder,
			JwtAuthenticationConverter jwtAuthenticationConverter,
			JwtTokenService jwtTokenService,
			String username,
			String description) {
		UUID userId = registerAndAuthenticateCitizen(
				registerHandler, jwtDecoder, jwtAuthenticationConverter, jwtTokenService, username, username + "@test.local");
		String subjectLookupKey = new StubSubjectLookupKeyDeriver().compute(userId);
		var result = submitHandler.handle(new SubmitReportCaseCommand(
				"SOCIAL_ORDER",
				description,
				null,
				10.7720,
				106.6979,
				"12",
				"7948",
				"Test address",
				UrgencyTestFixtures.noAnswers(),
				List.of(),
				true,
				subjectLookupKey));
		return result.caseId();
	}

	public static UUID registerAndAuthenticateCitizen(
			RegisterCitizenHandler registerHandler,
			JwtDecoder jwtDecoder,
			JwtAuthenticationConverter jwtAuthenticationConverter,
			JwtTokenService jwtTokenService,
			String username,
			String email) {
		var registered = registerHandler.handle(CitizenTestFixtures.registerCommand(username, email));
		var jwt = jwtDecoder.decode(registered.accessToken());
		TestSecurityContext.setJwt(jwt, jwtAuthenticationConverter);
		return jwtTokenService.fromJwt(jwt).id();
	}
}
