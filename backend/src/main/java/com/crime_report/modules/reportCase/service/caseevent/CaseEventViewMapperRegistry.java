package com.crime_report.modules.reportCase.service.caseevent;

import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Component
public class CaseEventViewMapperRegistry {

	private final Map<String, CaseEventViewMapper> mapperMap;
	private final UnknownCaseEventMapper fallbackMapper;

	public CaseEventViewMapperRegistry(
			List<CaseEventViewMapper> mappers,
			UnknownCaseEventMapper fallbackMapper) {
		this.mapperMap = mappers.stream()
				.filter(mapper -> !"UNKNOWN".equals(mapper.supportedEventType()))
				.collect(Collectors.toMap(
						CaseEventViewMapper::supportedEventType,
						Function.identity()));
		this.fallbackMapper = fallbackMapper;
	}

	public CaseEventViewMapper getMapper(String eventType) {
		return mapperMap.getOrDefault(eventType, fallbackMapper);
	}
}
