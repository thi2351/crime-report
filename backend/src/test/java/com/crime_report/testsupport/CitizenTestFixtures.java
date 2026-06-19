package com.crime_report.testsupport;

import com.crime_report.modules.auth.business.command.RegisterCitizenCommand;

public final class CitizenTestFixtures {

	private CitizenTestFixtures() {
	}

	public static RegisterCitizenCommand registerCommand(String username, String email) {
		return RegisterCitizenCommand.forTest(username, email);
	}
}
