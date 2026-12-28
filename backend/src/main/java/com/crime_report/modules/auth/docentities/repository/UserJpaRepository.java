package com.crime_report.modules.auth.docentities.repository;

import com.crime_report.modules.auth.docentities.UserEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface UserJpaRepository extends JpaRepository<UserEntity, UUID> {

	boolean existsByUsername(String username);

	boolean existsByEmail(String email);

	@Query("SELECT u FROM UserEntity u LEFT JOIN FETCH u.roles WHERE u.username = :username")
	Optional<UserEntity> findByUsernameWithRoles(@Param("username") String username);

	@Query("SELECT u FROM UserEntity u LEFT JOIN FETCH u.roles WHERE u.id = :id")
	Optional<UserEntity> findByIdWithRoles(@Param("id") UUID id);

	@Query("SELECT u.username FROM UserEntity u WHERE u.id = :id")
	Optional<String> findUsernameById(@Param("id") UUID id);
}
