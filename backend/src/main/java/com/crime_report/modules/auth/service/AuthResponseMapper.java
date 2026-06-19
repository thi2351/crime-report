package com.crime_report.modules.auth.service;

import com.crime_report.modules.auth.docEntities.UserEntity;
import com.crime_report.modules.auth.docEntities.repository.UserJpaRepository;
import com.crime_report.modules.auth.domain.AccountType;
import com.crime_report.modules.auth.domain.CurrentUser;
import com.crime_report.modules.auth.domain.Jurisdiction;
import com.crime_report.modules.auth.webmodels.AuthResponse;
import com.crime_report.modules.auth.webmodels.UserProfileResponse;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class AuthResponseMapper {

	private final UserPermissionService userPermissionService;
	private final UserJpaRepository userRepository;

	public AuthResponseMapper(UserPermissionService userPermissionService, UserJpaRepository userRepository) {
		this.userPermissionService = userPermissionService;
		this.userRepository = userRepository;
	}

	public AuthResponse toAuthResponse(JwtTokenService.IssuedTokens tokens, CurrentUser user) {
		return new AuthResponse(
				tokens.accessToken(),
				tokens.refreshToken(),
				"Bearer",
				tokens.expiresInSeconds(),
				toProfile(user));
	}

	public AuthResponse toRefreshResponse(String accessToken, long expiresInSeconds, CurrentUser user) {
		return new AuthResponse(accessToken, null, "Bearer", expiresInSeconds, toProfile(user));
	}

	public UserProfileResponse toProfile(CurrentUser user) {
		var permissions = userPermissionService.resolvePermissionCodes(user.id());
		List<Jurisdiction> jurisdictions = user.jurisdictions() != null ? user.jurisdictions() : List.of();
		String fullName = null;
		String phoneNumber = null;
		String email = null;
		String address = null;
		if (user.accountType() == AccountType.CITIZEN) {
			var entity = userRepository.findById(user.id()).orElse(null);
			if (entity != null) {
				fullName = entity.getFullName();
				phoneNumber = entity.getPhoneNumber();
				email = entity.getEmail();
				address = entity.getAddress();
			}
		}
		return new UserProfileResponse(
				user.username(),
				fullName,
				phoneNumber,
				email,
				address,
				user.accountType().value(),
				user.roles().stream().map(Enum::name).toList(),
				permissions,
				JwtTokenService.deriveScopeLevel(jurisdictions),
				JwtTokenService.deriveJurisdictionIds(jurisdictions));
	}

	public UserProfileResponse toProfile(UserEntity user, CurrentUser currentUser) {
		return toProfile(currentUser);
	}
}
