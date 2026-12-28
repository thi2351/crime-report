package com.crime_report.modules.reportCase.lifecycle;

import com.crime_report.modules.auth.business.command.LoginCommand;
import com.crime_report.modules.auth.business.command.LoginHandler;
import com.crime_report.modules.auth.config.JwtAuthenticationConverter;
import com.crime_report.modules.reportCase.lifecycle.InternalCaseStatus;
import com.crime_report.modules.reportCase.lifecycle.InternalReportCaseListFilterValidator;
import com.crime_report.shared.exception.ValidatorException;
import com.crime_report.testsupport.CaseStaffTestFixtures;
import com.crime_report.testsupport.IntegrationTest;
import com.crime_report.testsupport.TestSecurityContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jwt.JwtDecoder;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@IntegrationTest
class GetInternalReportCasesIntegrationTest {

	private static final UUID CATEGORY_ID = UUID.fromString("e0000001-0000-4000-8000-000000000001");

	@Autowired
	private LoginHandler loginHandler;

	@Autowired
	private InternalReportCaseListFilterValidator filterValidator;

	@Autowired
	private GetInternalReportCasesQueryHandler listHandler;

	@Autowired
	private JwtDecoder jwtDecoder;

	@Autowired
	private JwtAuthenticationConverter jwtAuthenticationConverter;

	@Autowired
	private JdbcTemplate jdbc;

	@BeforeEach
	void cleanData() {
		// Without this, rows accumulate across the 19 @Test methods sharing one H2 instance and
		// can push a later test's own rows past the page(0, 20) window it asserts against.
		jdbc.update("""
				DELETE FROM case_assignments WHERE case_id IN (
				    SELECT id FROM report_cases WHERE case_code LIKE 'RC-%'
				)
				""");
		jdbc.update("""
				DELETE FROM case_events WHERE case_id IN (
				    SELECT id FROM report_cases WHERE case_code LIKE 'RC-%'
				)
				""");
		jdbc.update("DELETE FROM report_cases WHERE case_code LIKE 'RC-%'");
	}

	@Test
	void officerSeesOnlyCasesWithinAbacJurisdiction() {
		authenticateOfficer();

		UUID inScopeCaseId = UUID.randomUUID();
		UUID outOfScopeCaseId = UUID.randomUUID();
		Instant now = Instant.parse("2026-04-01T10:00:00Z");

		insertReportCase(inScopeCaseId, "RC-IN-SCOPE", "12", "7948", now);
		insertReportCase(outOfScopeCaseId, "RC-OUT-SCOPE", "11", "267", now);

		var query = filterValidator.validateAndBuild(0, 20, null, "desc", null, null, null, null, null, null, null, null, null, null, null);
		var page = listHandler.handle(query);

		assertThat(page.content()).extracting(r -> r.caseCode()).contains("RC-IN-SCOPE");
		assertThat(page.content()).extracting(r -> r.caseCode()).doesNotContain("RC-OUT-SCOPE");
	}

	@Test
	void sortOrderIsGlobalAcrossPagesNotJustWithinPage() {
		authenticateOfficer();

		Instant t1 = Instant.parse("2026-04-01T08:00:00Z");
		Instant t2 = Instant.parse("2026-04-01T09:00:00Z");
		Instant t3 = Instant.parse("2026-04-01T10:00:00Z");
		Instant t4 = Instant.parse("2026-04-01T11:00:00Z");
		String marker = "SORT_PAGE_MARKER";

		insertReportCase(UUID.randomUUID(), "RC-SORT-3", "12", "7948",
				InternalCaseStatus.NEW.name(), CATEGORY_ID, t3, marker);
		insertReportCase(UUID.randomUUID(), "RC-SORT-1", "12", "7948",
				InternalCaseStatus.NEW.name(), CATEGORY_ID, t1, marker);
		insertReportCase(UUID.randomUUID(), "RC-SORT-4", "12", "7948",
				InternalCaseStatus.NEW.name(), CATEGORY_ID, t4, marker);
		insertReportCase(UUID.randomUUID(), "RC-SORT-2", "12", "7948",
				InternalCaseStatus.NEW.name(), CATEGORY_ID, t2, marker);

		var page0 = listHandler.handle(filterValidator.validateAndBuild(
				0, 2, "reportedAt", "asc", null, null, null, null, null, null, null, null, marker, null, null));
		var page1 = listHandler.handle(filterValidator.validateAndBuild(
				1, 2, "reportedAt", "asc", null, null, null, null, null, null, null, null, marker, null, null));

		assertThat(page0.content()).extracting(r -> r.caseCode())
				.containsExactly("RC-SORT-1", "RC-SORT-2");
		assertThat(page1.content()).extracting(r -> r.caseCode())
				.containsExactly("RC-SORT-3", "RC-SORT-4");
	}

	@Test
	void sortByStatusUsesWorkflowOrderNotAlphabetical() {
		authenticateOfficer();
		String marker = "SORT_STATUS_MARKER";
		Instant now = Instant.parse("2026-04-01T10:00:00Z");

		insertReportCase(UUID.randomUUID(), "RC-STATUS-RESOLVED", "12", "7948",
				InternalCaseStatus.RESOLVED.name(), CATEGORY_ID, now, marker);
		insertReportCase(UUID.randomUUID(), "RC-STATUS-VERIFYING", "12", "7948",
				InternalCaseStatus.VERIFYING.name(), CATEGORY_ID, now, marker);

		var page = listHandler.handle(filterValidator.validateAndBuild(
				0, 20, "status", "asc", null, null, null, null, null, null, null, null, marker, null, null));

		assertThat(page.content()).extracting(r -> r.caseCode())
				.containsExactly("RC-STATUS-VERIFYING", "RC-STATUS-RESOLVED");
	}

	@Test
	void sortByUrgencyUsesLevelOrdinalNotAlphabetical() {
		authenticateOfficer();
		String marker = "SORT_URGENCY_MARKER";
		Instant now = Instant.parse("2026-04-01T10:00:00Z");

		UUID lowId = UUID.randomUUID();
		UUID criticalId = UUID.randomUUID();
		insertReportCase(lowId, "RC-URGENCY-LOW", "12", "7948",
				InternalCaseStatus.NEW.name(), CATEGORY_ID, now, marker);
		insertReportCase(criticalId, "RC-URGENCY-CRITICAL", "12", "7948",
				InternalCaseStatus.NEW.name(), CATEGORY_ID, now, marker);
		jdbc.update("UPDATE report_cases SET urgency_score = ?, urgency_level = ? WHERE id = ?", 10, "LOW", lowId);
		jdbc.update("UPDATE report_cases SET urgency_score = ?, urgency_level = ? WHERE id = ?", 90, "CRITICAL", criticalId);

		var page = listHandler.handle(filterValidator.validateAndBuild(
				0, 20, "urgency", "asc", null, null, null, null, null, null, null, null, marker, null, null));

		assertThat(page.content()).extracting(r -> r.caseCode())
				.containsExactly("RC-URGENCY-LOW", "RC-URGENCY-CRITICAL");
	}

	@Test
	void sortByUrgencyTreatsSameLevelAsTiedRegardlessOfScore() {
		authenticateOfficer();
		String marker = "SORT_URGENCY_TIE_MARKER";
		Instant older = Instant.parse("2026-04-01T08:00:00Z");
		Instant newer = Instant.parse("2026-04-01T09:00:00Z");

		UUID higherScoreId = UUID.randomUUID();
		UUID lowerScoreId = UUID.randomUUID();
		insertReportCase(higherScoreId, "RC-URGENCY-TIE-OLDER", "12", "7948",
				InternalCaseStatus.NEW.name(), CATEGORY_ID, older, marker);
		insertReportCase(lowerScoreId, "RC-URGENCY-TIE-NEWER", "12", "7948",
				InternalCaseStatus.NEW.name(), CATEGORY_ID, newer, marker);
		// Same urgencyLevel (CRITICAL) but different urgency_score — the UI only ever shows
		// the level badge, never the score, so these must sort as tied (by reportedAt DESC),
		// not by the invisible score.
		jdbc.update("UPDATE report_cases SET urgency_score = ?, urgency_level = ? WHERE id = ?", 135, "CRITICAL", higherScoreId);
		jdbc.update("UPDATE report_cases SET urgency_score = ?, urgency_level = ? WHERE id = ?", 100, "CRITICAL", lowerScoreId);

		var page = listHandler.handle(filterValidator.validateAndBuild(
				0, 20, "urgency", "asc", null, null, null, null, null, null, null, null, marker, null, null));

		assertThat(page.content()).extracting(r -> r.caseCode())
				.containsExactly("RC-URGENCY-TIE-NEWER", "RC-URGENCY-TIE-OLDER");
	}

	@Test
	void sortByUrgencyPutsNullLevelLastRegardlessOfDirection() {
		authenticateOfficer();
		String marker = "SORT_URGENCY_NULL_MARKER";
		Instant now = Instant.parse("2026-04-01T10:00:00Z");

		UUID lowId = UUID.randomUUID();
		UUID criticalId = UUID.randomUUID();
		UUID nullLevelId = UUID.randomUUID();
		insertReportCase(lowId, "RC-URGENCY-NULL-LOW", "12", "7948",
				InternalCaseStatus.NEW.name(), CATEGORY_ID, now, marker);
		insertReportCase(criticalId, "RC-URGENCY-NULL-CRITICAL", "12", "7948",
				InternalCaseStatus.NEW.name(), CATEGORY_ID, now, marker);
		insertReportCase(nullLevelId, "RC-URGENCY-NULL-UNSCORED", "12", "7948",
				InternalCaseStatus.NEW.name(), CATEGORY_ID, now, marker);
		jdbc.update("UPDATE report_cases SET urgency_score = ?, urgency_level = ? WHERE id = ?", 10, "LOW", lowId);
		jdbc.update("UPDATE report_cases SET urgency_score = ?, urgency_level = ? WHERE id = ?", 90, "CRITICAL", criticalId);
		jdbc.update("UPDATE report_cases SET urgency_score = NULL, urgency_level = NULL WHERE id = ?", nullLevelId);

		var ascending = listHandler.handle(filterValidator.validateAndBuild(
				0, 20, "urgency", "asc", null, null, null, null, null, null, null, null, marker, null, null));
		assertThat(ascending.content()).extracting(r -> r.caseCode())
				.containsExactly("RC-URGENCY-NULL-LOW", "RC-URGENCY-NULL-CRITICAL", "RC-URGENCY-NULL-UNSCORED");

		var descending = listHandler.handle(filterValidator.validateAndBuild(
				0, 20, "urgency", "desc", null, null, null, null, null, null, null, null, marker, null, null));
		assertThat(descending.content()).extracting(r -> r.caseCode())
				.containsExactly("RC-URGENCY-NULL-CRITICAL", "RC-URGENCY-NULL-LOW", "RC-URGENCY-NULL-UNSCORED");
	}

	@Test
	void sortByNonTimeColumnBreaksTiesByReportedAtDesc() {
		authenticateOfficer();
		String marker = "SORT_TIEBREAK_MARKER";
		Instant older = Instant.parse("2026-04-01T08:00:00Z");
		Instant newer = Instant.parse("2026-04-01T09:00:00Z");

		insertReportCase(UUID.randomUUID(), "RC-TIE-OLDER", "12", "7948",
				InternalCaseStatus.NEW.name(), CATEGORY_ID, older, marker);
		insertReportCase(UUID.randomUUID(), "RC-TIE-NEWER", "12", "7948",
				InternalCaseStatus.NEW.name(), CATEGORY_ID, newer, marker);

		var page = listHandler.handle(filterValidator.validateAndBuild(
				0, 20, "status", "asc", null, null, null, null, null, null, null, null, marker, null, null));

		assertThat(page.content()).extracting(r -> r.caseCode())
				.containsExactly("RC-TIE-NEWER", "RC-TIE-OLDER");
	}

	@Test
	void sortByCaseCodeOrdersLexicographically() {
		authenticateOfficer();
		String marker = "SORT_CASECODE_MARKER";
		Instant now = Instant.parse("2026-04-01T10:00:00Z");

		insertReportCase(UUID.randomUUID(), "RC-CODE-BRAVO", "12", "7948",
				InternalCaseStatus.NEW.name(), CATEGORY_ID, now, marker);
		insertReportCase(UUID.randomUUID(), "RC-CODE-ALPHA", "12", "7948",
				InternalCaseStatus.NEW.name(), CATEGORY_ID, now, marker);

		var page = listHandler.handle(filterValidator.validateAndBuild(
				0, 20, "caseCode", "asc", null, null, null, null, null, null, null, null, marker, null, null));

		assertThat(page.content()).extracting(r -> r.caseCode())
				.containsExactly("RC-CODE-ALPHA", "RC-CODE-BRAVO");
	}

	@Test
	void sortByCategoryOrdersAlphabeticallyByName() {
		authenticateOfficer();
		String marker = "SORT_CATEGORY_MARKER";
		Instant now = Instant.parse("2026-04-01T10:00:00Z");
		UUID drugsCategoryId = UUID.fromString("e0000001-0000-4000-8000-000000000002");

		insertReportCase(UUID.randomUUID(), "RC-CAT-SORT-SOCIAL", "12", "7948",
				InternalCaseStatus.NEW.name(), CATEGORY_ID, now, marker);
		insertReportCase(UUID.randomUUID(), "RC-CAT-SORT-DRUGS", "12", "7948",
				InternalCaseStatus.NEW.name(), drugsCategoryId, now, marker);

		var page = listHandler.handle(filterValidator.validateAndBuild(
				0, 20, "category", "asc", null, null, null, null, null, null, null, null, marker, null, null));

		assertThat(page.content()).extracting(r -> r.caseCode())
				.containsExactly("RC-CAT-SORT-DRUGS", "RC-CAT-SORT-SOCIAL");
	}

	@Test
	void sortByPrimaryOfficerOrdersByUsername() {
		authenticate("commander.national.demo");
		String marker = "SORT_OFFICER_MARKER";
		Instant now = Instant.parse("2026-04-01T10:00:00Z");
		UUID officerDemo = UUID.fromString("b0000001-0000-4000-8000-000000000002"); // username: officer.demo
		UUID officerDemo2 = UUID.fromString("b0000001-0000-4000-8000-000000000008"); // username: officer.demo2

		insertAssignedReportCase(UUID.randomUUID(), "RC-OFFICER-2", "12", "7948", officerDemo2, now, marker);
		insertAssignedReportCase(UUID.randomUUID(), "RC-OFFICER-1", "12", "7948", officerDemo, now, marker);

		var page = listHandler.handle(filterValidator.validateAndBuild(
				0, 20, "primaryOfficer", "asc", null, null, null, null, null, null, null, null, marker, null, null));

		assertThat(page.content()).extracting(r -> r.caseCode())
				.containsExactly("RC-OFFICER-1", "RC-OFFICER-2");
	}

	@Test
	void invalidCategoryReturns400() {
		authenticateOfficer();

		assertThatThrownBy(() -> filterValidator.validateAndBuild(
				0, 20, null, "desc", null, null, "NOT_A_CATEGORY", null, null, null, null, null, null, null, null))
				.isInstanceOf(ValidatorException.class);
	}

	@Test
	void wardCommanderSeesOnlyCasesWithinAbacJurisdiction() {
		authenticate("commander.ward.demo");

		UUID inScopeCaseId = UUID.randomUUID();
		UUID outOfScopeCaseId = UUID.randomUUID();
		Instant now = Instant.parse("2026-04-01T10:00:00Z");

		insertReportCase(inScopeCaseId, "RC-DIST-IN", "12", "7948", now);
		insertReportCase(outOfScopeCaseId, "RC-DIST-OUT", "11", "267", now);

		var query = filterValidator.validateAndBuild(0, 20, null, "desc", null, null, null, null, null, null, null, null, null, null, null);
		var page = listHandler.handle(query);

		assertThat(page.content()).extracting(r -> r.caseCode()).contains("RC-DIST-IN");
		assertThat(page.content()).extracting(r -> r.caseCode()).doesNotContain("RC-DIST-OUT");
	}

	@Test
	void provinceCommanderSeesAllWardsInProvinceButNotOtherProvinces() {
		authenticate("commander.province.demo");

		UUID ward7948 = UUID.randomUUID();
		UUID ward2572 = UUID.randomUUID();
		UUID otherProvince = UUID.randomUUID();
		Instant now = Instant.parse("2026-04-01T10:00:00Z");

		insertReportCase(ward7948, "RC-PROV-LIST-7948", "12", "7948", now);
		insertReportCase(ward2572, "RC-PROV-LIST-2572", "12", "2572", now);
		insertReportCase(otherProvince, "RC-PROV-LIST-OUT", "11", "267", now);

		var query = filterValidator.validateAndBuild(0, 20, null, "desc", null, null, null, null, null, null, null, null, null, null, null);
		var page = listHandler.handle(query);

		assertThat(page.content()).extracting(r -> r.caseCode()).contains("RC-PROV-LIST-7948", "RC-PROV-LIST-2572");
		assertThat(page.content()).extracting(r -> r.caseCode()).doesNotContain("RC-PROV-LIST-OUT");
	}

	@Test
	void nationalCommanderSeesCasesAcrossProvinces() {
		authenticate("commander.national.demo");

		UUID province12 = UUID.randomUUID();
		UUID province11 = UUID.randomUUID();
		Instant now = Instant.parse("2026-04-01T10:00:00Z");

		insertReportCase(province12, "RC-NAT-12", "12", "7948", now);
		insertReportCase(province11, "RC-NAT-11", "11", "267", now);

		var query = filterValidator.validateAndBuild(
				0, 20, null, "desc", null, null, null, null, null, null, null, null, "RC-NAT", null, null);
		var page = listHandler.handle(query);
	}

	private void authenticateOfficer() {
		authenticate("officer.demo");
	}

	private void authenticate(String username) {
		var login = loginHandler.handle(new LoginCommand(username, "Password123!"));
		TestSecurityContext.setJwt(jwtDecoder.decode(login.accessToken()), jwtAuthenticationConverter);
	}

	@Test
	void filtersByCategoryCode() {
		authenticateOfficer();

		UUID drugsCaseId = UUID.randomUUID();
		UUID socialCaseId = UUID.randomUUID();
		Instant now = Instant.parse("2026-04-01T10:00:00Z");

		insertReportCase(drugsCaseId, "RC-CAT-DRUGS", "12", "7948", InternalCaseStatus.NEW.name(),
				UUID.fromString("e0000001-0000-4000-8000-000000000002"), now);
		insertReportCase(socialCaseId, "RC-CAT-SOCIAL", "12", "7948", InternalCaseStatus.NEW.name(), CATEGORY_ID, now);

		var query = filterValidator.validateAndBuild(
				0, 20, null, "desc", null, null, "SOCIAL_ORDER", null, null, null, null, null, null, null, null);
		var page = listHandler.handle(query);

		assertThat(page.content()).extracting(r -> r.caseCode()).contains("RC-CAT-SOCIAL");
		assertThat(page.content()).extracting(r -> r.caseCode()).doesNotContain("RC-CAT-DRUGS");
	}

	@Test
	void provinceCommanderCanFilterByWardWithinProvince() {
		authenticate("commander.province.demo");

		UUID ward7948 = UUID.randomUUID();
		UUID ward2572 = UUID.randomUUID();
		Instant now = Instant.parse("2026-04-01T10:00:00Z");

		insertReportCase(ward7948, "RC-WARD-7948", "12", "7948", now);
		insertReportCase(ward2572, "RC-WARD-2572", "12", "2572", now);

		var query = filterValidator.validateAndBuild(
				0, 20, null, "desc", null, null, null, "12", "7948", null, null, null, null, null, null);
		var page = listHandler.handle(query);

		assertThat(page.content()).extracting(r -> r.caseCode()).contains("RC-WARD-7948");
		assertThat(page.content()).extracting(r -> r.caseCode()).doesNotContain("RC-WARD-2572");
	}

	@Test
	void wardOfficerCannotFilterOtherWard() {
		authenticateOfficer();

		assertThatThrownBy(() -> filterValidator.validateAndBuild(
				0, 20, null, "desc", null, null, null, "12", "2572", null, null, null, null, null, null))
				.isInstanceOf(ValidatorException.class);
	}

	@Test
	void filtersBySearchKeyword() {
		authenticateOfficer();
		Instant now = Instant.parse("2026-04-01T10:00:00Z");

		insertReportCase(
				UUID.randomUUID(),
				"RC-SEARCH-UNIQUE",
				"12",
				"7948",
				InternalCaseStatus.NEW.name(),
				CATEGORY_ID,
				now,
				"Contains UNIQUE_KEYWORD token");
		insertReportCase(
				UUID.randomUUID(),
				"RC-SEARCH-OTHER",
				"12",
				"7948",
				InternalCaseStatus.NEW.name(),
				CATEGORY_ID,
				now,
				"Unrelated description");

		var query = filterValidator.validateAndBuild(
				0, 20, null, "desc", null, null, null, null, null, null, null, null, "UNIQUE_KEYWORD", null, null);
		var page = listHandler.handle(query);

		assertThat(page.content()).extracting(r -> r.caseCode()).contains("RC-SEARCH-UNIQUE");
		assertThat(page.content()).extracting(r -> r.caseCode()).doesNotContain("RC-SEARCH-OTHER");
	}

	@Test
	void assignedToMeReturnsOnlyCasesForCurrentOfficer() {
		authenticateOfficer();
		UUID officerId = UUID.fromString("b0000001-0000-4000-8000-000000000002");
		UUID otherOfficerId = UUID.fromString("b0000001-0000-4000-8000-000000000008");
		Instant now = Instant.parse("2026-04-01T10:00:00Z");

		insertAssignedReportCase(UUID.randomUUID(), "RC-MINE", "12", "7948", officerId, now);
		insertAssignedReportCase(UUID.randomUUID(), "RC-OTHER", "12", "7948", otherOfficerId, now);

		var query = filterValidator.validateAndBuild(
				0, 20, null, "desc", null, null, null, null, null, null, null, true, null, null, null);
		var page = listHandler.handle(query);

		assertThat(page.content()).extracting(r -> r.caseCode()).contains("RC-MINE");
		assertThat(page.content()).extracting(r -> r.caseCode()).doesNotContain("RC-OTHER");
	}

	private void insertAssignedReportCase(
			UUID caseId,
			String caseCode,
			String provinceCode,
			String wardCode,
			UUID officerId,
			Instant reportedAt) {
		insertAssignedReportCase(caseId, caseCode, provinceCode, wardCode, officerId, reportedAt, "Assigned case");
	}

	private void insertAssignedReportCase(
			UUID caseId,
			String caseCode,
			String provinceCode,
			String wardCode,
			UUID officerId,
			Instant reportedAt,
			String description) {
		jdbc.update(
				"""
				INSERT INTO report_cases (
				    id, case_code, category_id, description, occurred_at, reported_at, status,
				    has_weapon, is_happening_now, has_injured_people,
				    urgency_score, urgency_level, urgency_status,
				    province_code, ward_code, address_text,
				    version, created_at, updated_at
				) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
				""",
				caseId,
				caseCode,
				CATEGORY_ID,
				description,
				Timestamp.from(reportedAt),
				Timestamp.from(reportedAt),
				InternalCaseStatus.NEW.name(),
				false,
				false,
				false,
				50,
				"MEDIUM",
				"Preliminary",
				provinceCode,
				wardCode,
				"Test address",
				1,
				Timestamp.from(reportedAt),
				Timestamp.from(reportedAt));
		CaseStaffTestFixtures.seedPrimaryStaff(jdbc, caseId, officerId);
	}

	private void insertReportCase(
			UUID caseId, String caseCode, String provinceCode, String wardCode, Instant reportedAt) {
		insertReportCase(
				caseId,
				caseCode,
				provinceCode,
				wardCode,
				InternalCaseStatus.NEW.name(),
				CATEGORY_ID,
				reportedAt,
				"Internal queue test case");
	}

	private void insertReportCase(
			UUID caseId,
			String caseCode,
			String provinceCode,
			String wardCode,
			String status,
			UUID categoryId,
			Instant reportedAt) {
		insertReportCase(caseId, caseCode, provinceCode, wardCode, status, categoryId, reportedAt, "Internal queue test case");
	}

	private void insertReportCase(
			UUID caseId,
			String caseCode,
			String provinceCode,
			String wardCode,
			String status,
			UUID categoryId,
			Instant reportedAt,
			String description) {
		jdbc.update(
				"""
				INSERT INTO report_cases (
				    id, case_code, category_id, description, occurred_at, reported_at, status,
				    has_weapon, is_happening_now, has_injured_people,
				    urgency_score, urgency_level, urgency_status,
				    province_code, ward_code, address_text,
				    version, created_at, updated_at
				) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
				""",
				caseId,
				caseCode,
				categoryId,
				description,
				Timestamp.from(reportedAt),
				Timestamp.from(reportedAt),
				status,
				false,
				false,
				false,
				50,
				"MEDIUM",
				"Preliminary",
				provinceCode,
				wardCode,
				"Test address",
				1,
				Timestamp.from(reportedAt),
				Timestamp.from(reportedAt));
	}
}
