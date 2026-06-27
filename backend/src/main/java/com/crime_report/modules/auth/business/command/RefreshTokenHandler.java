package com.crime_report.modules.auth.business.command;

import com.crime_report.shared.exception.AuthErrors;

import com.crime_report.modules.auth.docEntities.UserEntity;
import com.crime_report.modules.auth.docEntities.repository.UserJpaRepository;
import com.crime_report.modules.auth.service.AuthResponseMapper;
import com.crime_report.modules.auth.service.JwtTokenService;
import com.crime_report.modules.auth.webmodels.AuthResponse;
import com.crime_report.shared.exception.Errors;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class RefreshTokenHandler {

	private final UserJpaRepository userRepository;
	private final JwtTokenService jwtTokenService;
	private final AuthResponseMapper authResponseMapper;

	public RefreshTokenHandler(
			UserJpaRepository userRepository,
			JwtTokenService jwtTokenService,
			AuthResponseMapper authResponseMapper) {
		this.userRepository = userRepository;
		this.jwtTokenService = jwtTokenService;
		this.authResponseMapper = authResponseMapper;
	}

	@Transactional(readOnly = true)
	public AuthResponse handle(String refreshToken) {
		try {
			var userId = jwtTokenService.parseRefreshTokenUserId(refreshToken);
			UserEntity user = userRepository.findByIdWithRoles(userId)
					.orElseThrow(Errors::userNotFound);
			if (!user.isActive()) {
				throw Errors.unauthorized(AuthErrors.ACCOUNT_DISABLED);
			}
			String accessToken = jwtTokenService.refreshAccessToken(refreshToken, user);
			var currentUser = jwtTokenService.toCurrentUser(user);
			return authResponseMapper.toRefreshResponse(
					accessToken,
					jwtTokenService.getAccessTokenTtlSeconds(),
					currentUser);
		} catch (JwtException ex) {
			throw Errors.invalidToken();
		}
	}
}
