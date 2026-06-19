package com.crime_report.modules.auth.controller;

import com.crime_report.modules.auth.business.command.LoginCommand;
import com.crime_report.modules.auth.business.command.LoginHandler;
import com.crime_report.modules.auth.business.command.RefreshTokenHandler;
import com.crime_report.modules.auth.business.command.RegisterCitizenCommand;
import com.crime_report.modules.auth.business.command.RegisterCitizenHandler;
import com.crime_report.modules.auth.service.AuthResponseMapper;
import com.crime_report.modules.auth.service.CurrentUserService;
import com.crime_report.modules.auth.webmodels.AuthResponse;
import com.crime_report.modules.auth.webmodels.LoginRequest;
import com.crime_report.modules.auth.webmodels.RefreshTokenRequest;
import com.crime_report.modules.auth.webmodels.RegisterRequest;
import com.crime_report.modules.auth.webmodels.UserProfileResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * HTTP gate: {@code /register}, {@code /login}, {@code /refresh} are {@code permitAll};
 * {@code /me} requires authenticated JWT. No handler-level {@code @PreAuthorize}.
 */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

	private final RegisterCitizenHandler registerHandler;
	private final LoginHandler loginHandler;
	private final RefreshTokenHandler refreshTokenHandler;
	private final CurrentUserService currentUserService;
	private final AuthResponseMapper authResponseMapper;

	public AuthController(
			RegisterCitizenHandler registerHandler,
			LoginHandler loginHandler,
			RefreshTokenHandler refreshTokenHandler,
			CurrentUserService currentUserService,
			AuthResponseMapper authResponseMapper) {
		this.registerHandler = registerHandler;
		this.loginHandler = loginHandler;
		this.refreshTokenHandler = refreshTokenHandler;
		this.currentUserService = currentUserService;
		this.authResponseMapper = authResponseMapper;
	}

	@PostMapping("/register")
	@ResponseStatus(HttpStatus.CREATED)
	public AuthResponse register(@Valid @RequestBody RegisterRequest request) {
		return registerHandler.handle(new RegisterCitizenCommand(
				request.username(),
				request.email(),
				request.password(),
				request.fullName(),
				request.phoneNumber(),
				request.address()));
	}

	@PostMapping("/login")
	public AuthResponse login(@Valid @RequestBody LoginRequest request) {
		return loginHandler.handle(new LoginCommand(request.username(), request.password()));
	}

	@PostMapping("/refresh")
	public AuthResponse refresh(@Valid @RequestBody RefreshTokenRequest request) {
		return refreshTokenHandler.handle(request.refreshToken());
	}

	@GetMapping("/me")
	public UserProfileResponse me() {
		return authResponseMapper.toProfile(currentUserService.requireCurrentUser());
	}
}
