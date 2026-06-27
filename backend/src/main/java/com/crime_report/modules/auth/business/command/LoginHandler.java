package com.crime_report.modules.auth.business.command;

import com.crime_report.shared.exception.AuthErrors;

import com.crime_report.modules.auth.docEntities.UserEntity;
import com.crime_report.modules.auth.docEntities.repository.UserJpaRepository;
import com.crime_report.modules.auth.service.AuthResponseMapper;
import com.crime_report.modules.auth.service.JwtTokenService;
import com.crime_report.modules.auth.webmodels.AuthResponse;
import com.crime_report.shared.exception.Errors;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class LoginHandler {

	private final UserJpaRepository userRepository;
	private final PasswordEncoder passwordEncoder;
	private final JwtTokenService jwtTokenService;
	private final AuthResponseMapper authResponseMapper;

	public LoginHandler(
			UserJpaRepository userRepository,
			PasswordEncoder passwordEncoder,
			JwtTokenService jwtTokenService,
			AuthResponseMapper authResponseMapper) {
		this.userRepository = userRepository;
		this.passwordEncoder = passwordEncoder;
		this.jwtTokenService = jwtTokenService;
		this.authResponseMapper = authResponseMapper;
	}

	@Transactional(readOnly = true)
	public AuthResponse handle(LoginCommand command) {
		UserEntity user = userRepository.findByUsernameWithRoles(command.username())
				.orElseThrow(() -> Errors.unauthorized(AuthErrors.INVALID_CREDENTIALS));

		if (!user.isActive()) {
			throw Errors.unauthorized(AuthErrors.ACCOUNT_DISABLED);
		}
		if (!passwordEncoder.matches(command.password(), user.getPasswordHash())) {
			throw Errors.unauthorized(AuthErrors.INVALID_CREDENTIALS);
		}

		var tokens = jwtTokenService.issueTokens(user);
		return authResponseMapper.toAuthResponse(tokens, jwtTokenService.toCurrentUser(user));
	}
}
