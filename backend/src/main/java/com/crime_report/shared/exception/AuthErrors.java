package com.crime_report.shared.exception;

public final class AuthErrors {

	public static final String USER_NOT_FOUND = "USER_NOT_FOUND";
	public static final String INVALID_TOKEN = "INVALID_TOKEN";

	public static final ErrorItem USERNAME_EXISTS =
			new ErrorItem("username", "existed", "Username already taken.");

	public static final ErrorItem EMAIL_EXISTS =
			new ErrorItem("email", "existed", "Email already registered.");

	public static final ErrorItem INVALID_CREDENTIALS =
			new ErrorItem("credentials", "invalid", "Invalid username or password.");

	public static final ErrorItem ACCOUNT_DISABLED =
			new ErrorItem("account", "disabled", "Account is disabled.");

	public static final ErrorItem AUTHENTICATION_REQUIRED =
			new ErrorItem("global", "unauthorized", "Authentication required.");

	public static final ErrorItem INVALID_REFRESH_TOKEN =
			new ErrorItem("refreshToken", "invalid", "Invalid or expired refresh token.");

	public static final ErrorItem REFRESH_TOKEN_USER_MISMATCH =
			new ErrorItem("refreshToken", "invalid", "Refresh token does not match user.");

	public static final ErrorItem USER_NOT_FOUND_ITEM =
			new ErrorItem("user", "not_found", "User not found.");

	private AuthErrors() {
	}
}
