package com.crime_report.modules.reportCase.docEntities;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "crime_categories")
public class CrimeCategoryEntity {

	@Id
	private UUID id;

	@Column(nullable = false, unique = true)
	private String code;

	@Column(nullable = false)
	private String name;

	private String description;

	@Column(name = "default_urgency_level")
	private String defaultUrgencyLevel;

	@Column(name = "base_urgency_score", nullable = false, columnDefinition = "INT NOT NULL DEFAULT 0")
	private int baseUrgencyScore;

	@Column(name = "default_department_type")
	private String defaultDepartmentType;

	@Column(name = "is_active", nullable = false)
	private boolean active;

	@Column(name = "created_at", nullable = false)
	private Instant createdAt;

	@Column(name = "updated_at", nullable = false)
	private Instant updatedAt;

	@Column(name = "deleted_at")
	private Instant deletedAt;

	public UUID getId() {
		return id;
	}

	public void setId(UUID id) {
		this.id = id;
	}

	public String getCode() {
		return code;
	}

	public void setCode(String code) {
		this.code = code;
	}

	public String getName() {
		return name;
	}

	public void setName(String name) {
		this.name = name;
	}

	public String getDescription() {
		return description;
	}

	public void setDescription(String description) {
		this.description = description;
	}

	public String getDefaultUrgencyLevel() {
		return defaultUrgencyLevel;
	}

	public void setDefaultUrgencyLevel(String defaultUrgencyLevel) {
		this.defaultUrgencyLevel = defaultUrgencyLevel;
	}

	public int getBaseUrgencyScore() {
		return baseUrgencyScore;
	}

	public void setBaseUrgencyScore(int baseUrgencyScore) {
		this.baseUrgencyScore = baseUrgencyScore;
	}

	public String getDefaultDepartmentType() {
		return defaultDepartmentType;
	}

	public void setDefaultDepartmentType(String defaultDepartmentType) {
		this.defaultDepartmentType = defaultDepartmentType;
	}

	public boolean isActive() {
		return active;
	}

	public void setActive(boolean active) {
		this.active = active;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public void setCreatedAt(Instant createdAt) {
		this.createdAt = createdAt;
	}

	public Instant getUpdatedAt() {
		return updatedAt;
	}

	public void setUpdatedAt(Instant updatedAt) {
		this.updatedAt = updatedAt;
	}

	public Instant getDeletedAt() {
		return deletedAt;
	}

	public void setDeletedAt(Instant deletedAt) {
		this.deletedAt = deletedAt;
	}
}
