package com.crime_report.modules.auth.service;

import com.crime_report.modules.auth.domain.AccountType;
import com.crime_report.modules.auth.domain.CurrentUser;
import com.crime_report.modules.auth.domain.Jurisdiction;
import com.crime_report.modules.auth.domain.RoleCode;
import com.crime_report.modules.auth.docEntities.OfficerJurisdictionEntity;
import com.crime_report.modules.auth.docEntities.RoleEntity;
import com.crime_report.modules.auth.docEntities.UserEntity;
import com.crime_report.modules.auth.docEntities.repository.OfficerJurisdictionJpaRepository;
import com.crime_report.shared.exception.Errors;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

@Service
public class JwtTokenService {

	public static final String CLAIM_TOKEN_TYPE = "token_type";
	public static final String CLAIM_ACCOUNT_TYPE = "account_type";
	public static final String CLAIM_ROLES = "roles";
	public static final String CLAIM_PERMISSIONS = "permissions";
	public static final String CLAIM_JURISDICTIONS = "jurisdictions";
	public static final String TOKEN_TYPE_ACCESS = "access";
	public static final String TOKEN_TYPE_REFRESH = "refresh";

	private final JwtEncoder jwtEncoder;
	private final JwtDecoder jwtDecoder;
	private final JwtProperties jwtProperties;
	private final OfficerJurisdictionJpaRepository jurisdictionRepository;
	private final UserPermissionService userPermissionService;

	public JwtTokenService(
			JwtEncoder jwtEncoder,
			JwtDecoder jwtDecoder,
			JwtProperties jwtProperties,
			OfficerJurisdictionJpaRepository jurisdictionRepository,
			UserPermissionService userPermissionService) {
		this.jwtEncoder = jwtEncoder;
		this.jwtDecoder = jwtDecoder;
		this.jwtProperties = jwtProperties;
		this.jurisdictionRepository = jurisdictionRepository;
		this.userPermissionService = userPermissionService;
	}

	public IssuedTokens issueTokens(UserEntity user) {
		CurrentUser currentUser = toCurrentUser(user);
		List<String> permissions = userPermissionService.resolvePermissionCodes(user.getId());
		String accessToken = encodeAccessToken(currentUser, permissions);
		String refreshToken = encodeRefreshToken(user.getId());
		return new IssuedTokens(accessToken, refreshToken, jwtProperties.getAccessTokenTtl().toSeconds());
	}

	public String refreshAccessToken(String refreshToken, UserEntity user) {
		validateRefreshToken(refreshToken, user.getId());
		List<String> permissions = userPermissionService.resolvePermissionCodes(user.getId());
		return encodeAccessToken(toCurrentUser(user), permissions);
	}

	public UUID parseRefreshTokenUserId(String refreshToken) {
		Jwt jwt = jwtDecoder.decode(refreshToken);
		if (!TOKEN_TYPE_REFRESH.equals(jwt.getClaimAsString(CLAIM_TOKEN_TYPE))) {
			throw Errors.invalidToken();
		}
		return UUID.fromString(jwt.getSubject());
	}

	public long getAccessTokenTtlSeconds() {
		return jwtProperties.getAccessTokenTtl().toSeconds();
	}

	private void validateRefreshToken(String refreshToken, UUID userId) {
		Jwt jwt = jwtDecoder.decode(refreshToken);
		if (!TOKEN_TYPE_REFRESH.equals(jwt.getClaimAsString(CLAIM_TOKEN_TYPE))) {
			throw Errors.invalidToken();
		}
		if (!userId.toString().equals(jwt.getSubject())) {
			throw Errors.unauthorized(Errors.REFRESH_TOKEN_USER_MISMATCH);
		}
	}

	public CurrentUser toCurrentUser(UserEntity user) {
		List<RoleCode> roles = user.getRoles().stream()
				.map(RoleEntity::getCode)
				.map(RoleCode::valueOf)
				.toList();
		AccountType accountType = AccountType.fromValue(user.getAccountType());
		List<Jurisdiction> jurisdictions = accountType == AccountType.INTERNAL
				? jurisdictionRepository.findByUserId(user.getId()).stream()
						.map(Jurisdiction::fromEntity)
						.toList()
				: List.of();
		return new CurrentUser(user.getId(), user.getUsername(), accountType, roles, jurisdictions);
	}

	public CurrentUser fromJwt(Jwt jwt) {
		List<String> roleNames = jwt.getClaimAsStringList(CLAIM_ROLES);
		List<RoleCode> roles;
		try {
			roles = roleNames == null
					? List.of()
					: roleNames.stream().map(RoleCode::valueOf).toList();
		} catch (IllegalArgumentException e) {
			throw Errors.invalidToken();
		}
		AccountType accountType;
		try {
			accountType = AccountType.fromValue(jwt.getClaimAsString(CLAIM_ACCOUNT_TYPE));
		} catch (IllegalArgumentException e) {
			throw Errors.invalidToken();
		}
		List<Jurisdiction> jurisdictions = parseJurisdictions(jwt);
		return new CurrentUser(
				UUID.fromString(jwt.getSubject()),
				jwt.getClaimAsString("username"),
				accountType,
				roles,
				jurisdictions);
	}

	private String encodeAccessToken(CurrentUser user, List<String> permissions) {
		Instant now = Instant.now();
		Instant expiresAt = now.plus(jwtProperties.getAccessTokenTtl());

		JwtClaimsSet.Builder builder = JwtClaimsSet.builder()
				.issuer(jwtProperties.getIssuer())
				.subject(user.id().toString())
				.issuedAt(now)
				.expiresAt(expiresAt)
				.claim("username", user.username())
				.claim(CLAIM_TOKEN_TYPE, TOKEN_TYPE_ACCESS)
				.claim(CLAIM_ACCOUNT_TYPE, user.accountType().value())
				.claim(CLAIM_ROLES, user.roles().stream().map(RoleCode::name).toList())
				.claim(CLAIM_PERMISSIONS, permissions);

		if (!user.jurisdictions().isEmpty()) {
			builder.claim(CLAIM_JURISDICTIONS, user.jurisdictions().stream().map(this::jurisdictionClaim).toList());
		}

		return jwtEncoder.encode(JwtEncoderParameters.from(jwsHeader(), builder.build())).getTokenValue();
	}

	public static String deriveScopeLevel(List<Jurisdiction> jurisdictions) {
		if (jurisdictions.isEmpty()) {
			return null;
		}
		Jurisdiction primary = jurisdictions.stream()
				.min(Comparator.comparingInt(JwtTokenService::jurisdictionScopeRank))
				.orElseThrow();
		return toJwtScopeLevel(primary.scopeLevel());
	}

	public static List<String> deriveJurisdictionIds(List<Jurisdiction> jurisdictions) {
		return jurisdictions.stream()
				.map(Jurisdiction::unitId)
				.filter(Objects::nonNull)
				.map(UUID::toString)
				.toList();
	}

	public static String toJwtScopeLevel(String dbScopeLevel) {
		if (dbScopeLevel == null || dbScopeLevel.isBlank()) {
			return null;
		}
		return switch (dbScopeLevel.toUpperCase()) {
			case "ALL" -> "NATIONAL";
			default -> dbScopeLevel.toUpperCase();
		};
	}

	private static int jurisdictionScopeRank(Jurisdiction jurisdiction) {
		if (jurisdiction.scopeLevel() == null) {
			return 99;
		}
		return switch (jurisdiction.scopeLevel().toUpperCase()) {
			case "ALL" -> 0;
			case "PROVINCE" -> 1;
			case "WARD" -> 2;
			default -> 99;
		};
	}

	private String encodeRefreshToken(UUID userId) {
		Instant now = Instant.now();
		JwtClaimsSet claims = JwtClaimsSet.builder()
				.issuer(jwtProperties.getIssuer())
				.subject(userId.toString())
				.issuedAt(now)
				.expiresAt(now.plus(jwtProperties.getRefreshTokenTtl()))
				.claim(CLAIM_TOKEN_TYPE, TOKEN_TYPE_REFRESH)
				.build();
		return jwtEncoder.encode(JwtEncoderParameters.from(jwsHeader(), claims)).getTokenValue();
	}

	private JwsHeader jwsHeader() {
		return JwsHeader.with(MacAlgorithm.HS256).build();
	}

	private Map<String, Object> jurisdictionClaim(Jurisdiction jurisdiction) {
		Map<String, Object> claim = new HashMap<>();
		claim.put("scope_level", jurisdiction.scopeLevel());
		claim.put("province_code", jurisdiction.provinceCode());
		claim.put("district_code", jurisdiction.districtCode());
		claim.put("ward_code", jurisdiction.wardCode());
		if (jurisdiction.unitId() != null) {
			claim.put("unit_id", jurisdiction.unitId().toString());
		}
		return claim;
	}

	@SuppressWarnings("unchecked")
	private List<Jurisdiction> parseJurisdictions(Jwt jwt) {
		List<Map<String, Object>> raw = jwt.getClaim(CLAIM_JURISDICTIONS);
		if (raw == null) {
			return List.of();
		}
		return raw.stream()
				.map(entry -> new Jurisdiction(
						(String) entry.get("scope_level"),
						(String) entry.get("province_code"),
						(String) entry.get("district_code"),
						(String) entry.get("ward_code"),
						entry.get("unit_id") == null ? null : UUID.fromString((String) entry.get("unit_id"))))
				.toList();
	}

	public record IssuedTokens(String accessToken, String refreshToken, long expiresInSeconds) {
	}
}
