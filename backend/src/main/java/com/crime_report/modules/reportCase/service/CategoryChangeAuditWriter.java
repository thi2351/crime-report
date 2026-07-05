package com.crime_report.modules.reportCase.service;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

import org.springframework.stereotype.Service;

import com.crime_report.modules.reportCase.docEntities.CategoryChangeAuditEntity;
import com.crime_report.modules.reportCase.docEntities.CrimeCategoryEntity;
import com.crime_report.modules.reportCase.docEntities.repository.CategoryChangeAuditJpaRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;

@Service
public class CategoryChangeAuditWriter {

	private static final ObjectMapper MAPPER = new ObjectMapper();

	private final CategoryChangeAuditJpaRepository auditRepository;

	public CategoryChangeAuditWriter(CategoryChangeAuditJpaRepository auditRepository) {
		this.auditRepository = auditRepository;
	}

	public void write(UUID actorUserId, String operation,
			CrimeCategoryEntity before, CrimeCategoryEntity after) {
		CrimeCategoryEntity ref = after != null ? after : before;
		var entity = new CategoryChangeAuditEntity();
		entity.setId(UUID.randomUUID());
		entity.setCategoryId(ref.getId());
		entity.setCategoryCode(ref.getCode());
		entity.setActorUserId(actorUserId);
		entity.setOperation(operation);
		entity.setBeforeState(before != null ? toJson(before) : null);
		entity.setAfterState(after != null ? toJson(after) : null);
		entity.setCreatedAt(Instant.now());
		auditRepository.save(entity);
	}

	private String toJson(CrimeCategoryEntity c) {
		Map<String, Object> map = new LinkedHashMap<>();
		map.put("code", c.getCode());
		map.put("name", c.getName());
		map.put("description", c.getDescription());
		map.put("defaultUrgencyLevel", c.getDefaultUrgencyLevel());
		map.put("baseUrgencyScore", c.getBaseUrgencyScore());
		map.put("defaultDepartmentType", c.getDefaultDepartmentType());
		map.put("active", c.isActive());
		map.put("deletedAt", c.getDeletedAt() != null ? c.getDeletedAt().toString() : null);
		try {
			return MAPPER.writeValueAsString(map);
		} catch (JsonProcessingException e) {
			throw new IllegalStateException("Failed to serialize category snapshot", e);
		}
	}
}
