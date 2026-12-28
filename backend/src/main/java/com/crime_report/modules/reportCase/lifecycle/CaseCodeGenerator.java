package com.crime_report.modules.reportCase.lifecycle;

import org.springframework.stereotype.Service;
import java.security.SecureRandom;
import java.time.Year;

@Service
public class CaseCodeGenerator {

	private static final String TOKEN_ALPHABET = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZ";
	private static final int TOKEN_LENGTH = 8;
	private static final SecureRandom SECURE_RANDOM = new SecureRandom();

	public String nextCaseCode() {
		int year = Year.now().getValue();
		return "CASE-" + year + "-" + randomToken();
	}

	private String randomToken() {
		StringBuilder token = new StringBuilder(TOKEN_LENGTH);
		for (int i = 0; i < TOKEN_LENGTH; i++) {
			token.append(TOKEN_ALPHABET.charAt(SECURE_RANDOM.nextInt(TOKEN_ALPHABET.length())));
		}
		return token.toString();
	}
}
