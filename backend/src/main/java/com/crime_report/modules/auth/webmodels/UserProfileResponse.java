package com.crime_report.modules.auth.webmodels;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.util.List;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record UserProfileResponse(
		String username,
		String fullName,
		String phoneNumber,
		String email,
		String address,
		String accountType,
		List<String> roles,
		List<String> permissions,
		String scopeLevel,
		List<String> jurisdictionIds) {
}
