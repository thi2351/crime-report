package com.crime_report.modules.auth.domain;

public record CitizenContactProfile(
		String fullName,
		String phoneNumber,
		String email,
		String address) {
}
