package com.crime_report.modules.auth.business.command;

import com.crime_report.shared.exception.AuthErrors;

import com.crime_report.modules.auth.docentities.RoleEntity;
import com.crime_report.modules.auth.docentities.UserEntity;
import com.crime_report.modules.auth.docentities.repository.RoleJpaRepository;
import com.crime_report.modules.auth.docentities.repository.UserJpaRepository;
import com.crime_report.modules.auth.domain.AccountType;
import com.crime_report.modules.auth.domain.RoleCode;
import com.crime_report.modules.auth.service.AuthResponseMapper;
import com.crime_report.modules.auth.service.JwtTokenService;
import com.crime_report.modules.auth.webmodels.AuthResponse;
import com.crime_report.shared.exception.Errors;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Set;
import java.util.UUID;

@Service
public class RegisterCitizenHandler {

	private final UserJpaRepository userRepository;
	private final RoleJpaRepository roleRepository;
	private final PasswordEncoder passwordEncoder;
	private final JwtTokenService jwtTokenService;
	private final AuthResponseMapper authResponseMapper;

	public RegisterCitizenHandler(
			UserJpaRepository userRepository,
			RoleJpaRepository roleRepository,
			PasswordEncoder passwordEncoder,
			JwtTokenService jwtTokenService,
			AuthResponseMapper authResponseMapper) {
		this.userRepository = userRepository;
		this.roleRepository = roleRepository;
		this.passwordEncoder = passwordEncoder;
		this.jwtTokenService = jwtTokenService;
		this.authResponseMapper = authResponseMapper;
	}

	@Transactional
	public AuthResponse handle(RegisterCitizenCommand command) {
		if (userRepository.existsByUsername(command.username())) {
			throw Errors.badRequest(AuthErrors.USERNAME_EXISTS);
		}
		if (command.email() != null && !command.email().isBlank() && userRepository.existsByEmail(command.email())) {
			throw Errors.badRequest(AuthErrors.EMAIL_EXISTS);
		}

		RoleEntity citizenRole = roleRepository.findByCode(RoleCode.CITIZEN.name())
				.orElseThrow(() -> new IllegalStateException("CITIZEN role not seeded"));

		Instant now = Instant.now();
		UserEntity user = new UserEntity();
		user.setId(UUID.randomUUID());
		user.setUsername(command.username());
		user.setEmail(command.email());
		user.setFullName(command.fullName());
		user.setPhoneNumber(command.phoneNumber());
		user.setAddress(command.address());
		user.setPasswordHash(passwordEncoder.encode(command.password()));
		user.setAccountType(AccountType.CITIZEN.value());
		user.setActive(true);
		user.setCreatedAt(now);
		user.setUpdatedAt(now);
		user.setRoles(Set.of(citizenRole));

		UserEntity saved = userRepository.save(user);
		var tokens = jwtTokenService.issueTokens(saved);
		return authResponseMapper.toAuthResponse(tokens, jwtTokenService.toCurrentUser(saved));
	}
}
