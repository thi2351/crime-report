package com.crime_report.modules.reportCase.docEntities.repository;

import java.time.Instant;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import com.crime_report.testsupport.IntegrationTest;
import com.crime_report.testsupport.QueuedCaseTestFixtures;

import static org.assertj.core.api.Assertions.assertThat;

@IntegrationTest
class UnitNotificationJdbcRepositoryTest {

	private static final UUID UNIT_W7948 = UUID.fromString("f0000001-0000-4000-8000-000000000001");
	private static final UUID OFFICER_DEMO = UUID.fromString("b0000001-0000-4000-8000-000000000002");

	@Autowired
	private UnitNotificationJdbcRepository unitNotificationRepository;

	@Autowired
	private JdbcTemplate jdbc;

	@Test
	void insertIfAbsentIsIdempotentForSameSourceEventAndUser() {
		UUID caseId = QueuedCaseTestFixtures.insertQueuedCase(
				jdbc, "TC-UNIT-NOTIF-1", UNIT_W7948, UNIT_W7948, "7948");
		UUID sourceEventId = UUID.randomUUID();
		Instant now = Instant.now();

		unitNotificationRepository.insertIfAbsent(
				UUID.randomUUID(), UNIT_W7948, OFFICER_DEMO, caseId, sourceEventId, "ROUTING_ACCEPTED", now);
		unitNotificationRepository.insertIfAbsent(
				UUID.randomUUID(), UNIT_W7948, OFFICER_DEMO, caseId, sourceEventId, "ROUTING_ACCEPTED", now);

		Integer count = jdbc.queryForObject(
				"SELECT count(*) FROM unit_notifications WHERE source_event_id = ? AND user_id = ?",
				Integer.class,
				sourceEventId,
				OFFICER_DEMO);

		assertThat(count).isEqualTo(1);
	}
}
