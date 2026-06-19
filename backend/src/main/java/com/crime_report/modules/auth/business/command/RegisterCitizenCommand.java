package com.crime_report.modules.auth.business.command;

public record RegisterCitizenCommand(
		String username,
		String email,
		String password,
		String fullName,
		String phoneNumber,
		String address) {

	public static RegisterCitizenCommand forTest(String username, String email) {
		return new RegisterCitizenCommand(
				username,
				email,
				"Password123!",
				"Nguyễn Test",
				"0900111222",
				"123 Test Street");
	}
}
