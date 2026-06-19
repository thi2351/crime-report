package com.crime_report.modules.auth.webmodels;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RegisterRequest(
		@NotBlank @Size(min = 3, max = 64) String username,
		@Email @Size(max = 255) String email,
		@NotBlank @Size(min = 8, max = 128) String password,
		@NotBlank @Size(max = 255) String fullName,
		@NotBlank @Size(max = 32) String phoneNumber,
		@Size(max = 500) String address) {
}
