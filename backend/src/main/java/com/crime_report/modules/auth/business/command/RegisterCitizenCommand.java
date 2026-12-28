package com.crime_report.modules.auth.business.command;

public record RegisterCitizenCommand(
		String username,
		String email,
		String password,
		String fullName,
		String phoneNumber,
		String address) {
}
