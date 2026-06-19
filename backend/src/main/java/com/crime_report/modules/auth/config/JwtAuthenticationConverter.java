package com.crime_report.modules.auth.config;

import com.crime_report.modules.auth.domain.RoleCode;
import com.crime_report.modules.auth.service.JwtTokenService;
import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Component
public class JwtAuthenticationConverter implements Converter<Jwt, AbstractAuthenticationToken> {

	@Override
	public AbstractAuthenticationToken convert(Jwt jwt) {
		if (!JwtTokenService.TOKEN_TYPE_ACCESS.equals(jwt.getClaimAsString(JwtTokenService.CLAIM_TOKEN_TYPE))) {
			return new JwtAuthenticationToken(jwt, List.of());
		}
		Collection<SimpleGrantedAuthority> authorities = new ArrayList<>();
		Set<String> added = new HashSet<>();

		List<String> roles = jwt.getClaimAsStringList(JwtTokenService.CLAIM_ROLES);
		if (roles != null) {
			for (String roleName : roles) {
				addAuthority(authorities, added, RoleCode.valueOf(roleName).authority());
			}
		}

		List<String> permissions = jwt.getClaimAsStringList(JwtTokenService.CLAIM_PERMISSIONS);
		if (permissions != null) {
			for (String permission : permissions) {
				addAuthority(authorities, added, permission);
			}
		}

		return new JwtAuthenticationToken(jwt, authorities);
	}

	private static void addAuthority(
			Collection<SimpleGrantedAuthority> authorities, Set<String> added, String authority) {
		if (added.add(authority)) {
			authorities.add(new SimpleGrantedAuthority(authority));
		}
	}
}
