package com.crime_report.testsupport;

import com.crime_report.modules.auth.business.command.RegisterCitizenCommand;

public final class CitizenTestFixtures {

	private CitizenTestFixtures() {
	}

	public static RegisterCitizenCommand registerCommand(String username, String email) {
		return new RegisterCitizenCommand(
				username,
				email,
				"Password123!",
				"Nguyễn Test",
				"0900111222",
				"123 Test Street");
	}
}
