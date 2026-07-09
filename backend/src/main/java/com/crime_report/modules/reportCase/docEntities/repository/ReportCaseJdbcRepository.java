package com.crime_report.modules.reportCase.docEntities.repository;

import com.crime_report.shared.exception.ReportCaseErrors;
import com.crime_report.shared.exception.RoutingErrors;

import com.crime_report.modules.auth.domain.CurrentUser;
import com.crime_report.modules.auth.service.JurisdictionMatcher;
import com.crime_report.modules.reportCase.domain.InternalCaseStatus;
import com.crime_report.modules.reportCase.domain.InternalReportCaseListFilter;
import com.crime_report.modules.reportCase.domain.InternalReportCaseSortKey;
import com.crime_report.modules.reportCase.domain.PublicCaseStatus;
import com.crime_report.modules.reportCase.domain.PublicStatusMapper;
import com.crime_report.modules.reportCase.domain.ReportCaseRow;
import com.crime_report.modules.reportCase.domain.ReportCaseWithCategoryRow;
import com.crime_report.modules.reportCase.domain.UnitQueueSql;
import com.crime_report.modules.urgencyscoring.domain.UrgencyAnswerMaps;
import com.crime_report.modules.urgencyscoring.domain.UrgencyLevel;
import com.crime_report.shared.exception.Errors;
import com.crime_report.shared.pagination.SortDirection;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

@Repository
public class ReportCaseJdbcRepository {

	private static final RowMapper<ReportCaseRow> ROW_MAPPER = (rs, rowNum) -> mapReportCaseRow(rs);

	private static final RowMapper<ReportCaseWithCategoryRow> LIST_ROW_MAPPER = (rs, rowNum) ->
			new ReportCaseWithCategoryRow(
					mapReportCaseRow(rs),
					rs.getString("category_code"),
					rs.getString("category_name"),
					rs.getString("primary_officer_username"),
					rs.getString("handling_unit_name"),
					rs.getString("receiving_unit_name"));

	private static final RowMapper<ReportCaseWithCategoryRow> CITIZEN_LIST_ROW_MAPPER = (rs, rowNum) ->
			new ReportCaseWithCategoryRow(
					mapReportCaseRow(rs),
					rs.getString("category_code"),
					rs.getString("category_name"),
					null,
					null,
					null);

	private static final String STATUS_SORT_EXPRESSION = buildOrdinalCaseExpression("rc.status", InternalCaseStatus.values());
	private static final String URGENCY_SORT_EXPRESSION = buildOrdinalCaseExpression("rc.urgency_level", UrgencyLevel.values());

	private static <E extends Enum<E>> String buildOrdinalCaseExpression(String column, E[] values) {
		StringBuilder sql = new StringBuilder("CASE ").append(column);
		for (int i = 0; i < values.length; i++) {
			sql.append(" WHEN '").append(values[i].name()).append("' THEN ").append(i);
		}
		return sql.append(" END").toString();
	}

	private final JdbcTemplate jdbc;

	public ReportCaseJdbcRepository(JdbcTemplate jdbcTemplate) {
		this.jdbc = jdbcTemplate;
	}

	public void insert(NewReportCase row) {
		if (usesH2()) {
			insertForH2(row);
			return;
		}
		var legacy = UrgencyAnswerMaps.legacyMirrorBooleansFromJson(row.urgencyAnswersJson());
		jdbc.update(
				"""
				INSERT INTO report_cases (
				    id, case_code, category_id, description,
				    occurred_at, reported_at, status,
				    has_weapon, is_happening_now, has_injured_people,
				    urgency_score, urgency_level, urgency_status,
				    urgency_answers,
				    province_code, ward_code, address_text,
				    incident_location, reporter_identity_id, version,
				    created_at, updated_at
				) VALUES (
				    ?, ?, ?, ?,
				    ?, ?, ?,
				    ?, ?, ?,
				    ?, ?, ?,
				    ?::jsonb,
				    ?, ?, ?,
				    ST_SetSRID(ST_MakePoint(?, ?), 4326)::geography, ?, ?,
				    ?, ?
				)
				""",
				row.id(),
				row.caseCode(),
				row.categoryId(),
				row.description(),
				row.occurredAt() == null ? null : Timestamp.from(row.occurredAt()),
				Timestamp.from(row.reportedAt()),
				row.status(),
				legacy.hasWeapon(),
				legacy.isHappeningNow(),
				legacy.hasInjuredPeople(),
				row.urgencyScore(),
				row.urgencyLevel(),
				row.urgencyStatus(),
				row.urgencyAnswersJson(),
				row.provinceCode(),
				row.wardCode(),
				row.addressText(),
				row.longitude(),
				row.latitude(),
				row.reporterIdentityId(),
				row.version(),
				Timestamp.from(row.createdAt()),
				Timestamp.from(row.updatedAt()));
	}

	/**
	 * Inserts a row when {@code case_code} is unused; returns the code on success.
	 * Uses {@code ON CONFLICT (case_code) DO NOTHING} so a duplicate does not abort the transaction.
	 */
	public Optional<String> insertIfCaseCodeNotExists(NewReportCase row) {
		if (usesH2()) {
			return insertIfCaseCodeNotExistsForH2(row);
		}
		var legacy = UrgencyAnswerMaps.legacyMirrorBooleansFromJson(row.urgencyAnswersJson());
		var codes = jdbc.query(
				"""
				INSERT INTO report_cases (
				    id, case_code, category_id, description,
				    occurred_at, reported_at, status,
				    has_weapon, is_happening_now, has_injured_people,
				    urgency_score, urgency_level, urgency_status,
				    urgency_answers,
				    province_code, ward_code, address_text,
				    incident_location, reporter_identity_id, version,
				    created_at, updated_at
				) VALUES (
				    ?, ?, ?, ?,
				    ?, ?, ?,
				    ?, ?, ?,
				    ?, ?, ?,
				    ?::jsonb,
				    ?, ?, ?,
				    ST_SetSRID(ST_MakePoint(?, ?), 4326)::geography, ?, ?,
				    ?, ?
				)
				ON CONFLICT (case_code) DO NOTHING
				RETURNING case_code
				""",
				(rs, rowNum) -> rs.getString("case_code"),
				row.id(),
				row.caseCode(),
				row.categoryId(),
				row.description(),
				row.occurredAt() == null ? null : Timestamp.from(row.occurredAt()),
				Timestamp.from(row.reportedAt()),
				row.status(),
				legacy.hasWeapon(),
				legacy.isHappeningNow(),
				legacy.hasInjuredPeople(),
				row.urgencyScore(),
				row.urgencyLevel(),
				row.urgencyStatus(),
				row.urgencyAnswersJson(),
				row.provinceCode(),
				row.wardCode(),
				row.addressText(),
				row.longitude(),
				row.latitude(),
				row.reporterIdentityId(),
				row.version(),
				Timestamp.from(row.createdAt()),
				Timestamp.from(row.updatedAt()));
		return codes.stream().findFirst();
	}

	private Optional<String> insertIfCaseCodeNotExistsForH2(NewReportCase row) {
		try {
			insertForH2(row);
			return Optional.of(row.caseCode());
		}
		catch (DuplicateKeyException ex) {
			if (isCaseCodeConflict(ex)) {
				return Optional.empty();
			}
			throw ex;
		}
	}

	private boolean isCaseCodeConflict(DuplicateKeyException ex) {
		Throwable cause = ex;
		while (cause != null) {
			if (cause instanceof SQLException sqlEx && "23505".equals(sqlEx.getSQLState())) {
				return true;
			}
			String message = cause.getMessage();
			if (message != null && message.toLowerCase().contains("case_code")) {
				return true;
			}
			cause = cause.getCause();
		}
		return false;
	}

	private void insertForH2(NewReportCase row) {
		var legacy = UrgencyAnswerMaps.legacyMirrorBooleansFromJson(row.urgencyAnswersJson());
		jdbc.update(
				"""
				INSERT INTO report_cases (
				    id, case_code, category_id, description,
				    occurred_at, reported_at, status,
				    has_weapon, is_happening_now, has_injured_people,
				    urgency_score, urgency_level, urgency_status,
				    urgency_answers,
				    province_code, ward_code, address_text,
				    reporter_identity_id, version,
				    created_at, updated_at
				) VALUES (
				    ?, ?, ?, ?,
				    ?, ?, ?,
				    ?, ?, ?,
				    ?, ?, ?,
				    ?,
				    ?, ?, ?,
				    ?, ?,
				    ?, ?
				)
				""",
				row.id(),
				row.caseCode(),
				row.categoryId(),
				row.description(),
				row.occurredAt() == null ? null : Timestamp.from(row.occurredAt()),
				Timestamp.from(row.reportedAt()),
				row.status(),
				legacy.hasWeapon(),
				legacy.isHappeningNow(),
				legacy.hasInjuredPeople(),
				row.urgencyScore(),
				row.urgencyLevel(),
				row.urgencyStatus(),
				row.urgencyAnswersJson(),
				row.provinceCode(),
				row.wardCode(),
				row.addressText(),
				row.reporterIdentityId(),
				row.version(),
				Timestamp.from(row.createdAt()),
				Timestamp.from(row.updatedAt()));
	}

	private boolean usesH2() {
		try (var connection = Objects.requireNonNull(jdbc.getDataSource()).getConnection()) {
			return connection.getMetaData().getURL().contains(":h2:");
		}
		catch (SQLException ex) {
			throw new IllegalStateException("Failed to detect database type", ex);
		}
	}

	public Optional<ReportCaseRow> findById(UUID id) {
		var rows = jdbc.query(
				"""
				SELECT rc.id, rc.case_code, rc.category_id, rc.description,
				       rc.occurred_at, rc.reported_at, rc.status,
				       rc.has_weapon, rc.is_happening_now, rc.has_injured_people,
				       rc.urgency_score, rc.urgency_level, rc.urgency_status, rc.urgency_answers,
				       rc.province_code, rc.ward_code, rc.address_text,
				       rc.handling_unit_id, pca.user_id AS primary_officer_id, rc.receiving_unit_id, rc.version, rc.created_at
				FROM report_cases rc
				LEFT JOIN case_assignments pca
				  ON pca.case_id = rc.id
				 AND pca.assignment_role = 'PRIMARY'
				 AND pca.removed_at IS NULL
				WHERE rc.id = ? AND rc.deleted_at IS NULL
				""",
				ROW_MAPPER,
				id);
		return rows.stream().findFirst();
	}

	public ReportCaseRow requireById(UUID id) {
		return findById(id).orElseThrow(() -> Errors.notFound(ReportCaseErrors.REPORT_CASE_NOT_FOUND));
	}

	public ReportCaseRow requireByCaseCode(String caseCode) {
		var rows = jdbc.query(
				"""
				SELECT rc.id, rc.case_code, rc.category_id, rc.description,
				       rc.occurred_at, rc.reported_at, rc.status,
				       rc.has_weapon, rc.is_happening_now, rc.has_injured_people,
				       rc.urgency_score, rc.urgency_level, rc.urgency_status, rc.urgency_answers,
				       rc.province_code, rc.ward_code, rc.address_text,
				       rc.handling_unit_id, pca.user_id AS primary_officer_id, rc.receiving_unit_id, rc.version, rc.created_at
				FROM report_cases rc
				LEFT JOIN case_assignments pca
				  ON pca.case_id = rc.id
				 AND pca.assignment_role = 'PRIMARY'
				 AND pca.removed_at IS NULL
				WHERE rc.case_code = ? AND rc.deleted_at IS NULL
				""",
				ROW_MAPPER,
				caseCode);
		return rows.stream().findFirst()
				.orElseThrow(() -> Errors.notFound(ReportCaseErrors.REPORT_CASE_NOT_FOUND));
	}

	public ReportCaseWithCategoryRow requireDetailById(UUID id) {
		return findDetailById(id).orElseThrow(() -> Errors.notFound(ReportCaseErrors.REPORT_CASE_NOT_FOUND));
	}

	public Optional<ReportCaseWithCategoryRow> findDetailById(UUID id) {
		var rows = jdbc.query(
				listSelectSql()
						+ listFromWithAssignmentSql()
						+ " WHERE rc.id = ? AND rc.deleted_at IS NULL",
				LIST_ROW_MAPPER,
				id);
		return rows.stream().findFirst();
	}

	/** Reporter-identity linkage for an active case; empty if the case is unknown or has none. */
	public Optional<UUID> findReporterIdentityIdByCaseId(UUID caseId) {
		var ids = jdbc.query(
				"""
				SELECT reporter_identity_id FROM report_cases
				WHERE id = ? AND deleted_at IS NULL
				""",
				(rs, rowNum) -> rs.getObject("reporter_identity_id", UUID.class),
				caseId);
		return ids.stream().findFirst().filter(Objects::nonNull);
	}

	public void updateStatus(UUID caseId, InternalCaseStatus toStatus, int expectedVersion) {
		Instant now = Instant.now();
		int updated = jdbc.update(
				"""
				UPDATE report_cases
				SET status = ?, version = version + 1, updated_at = ?
				WHERE id = ? AND version = ? AND deleted_at IS NULL
				""",
				toStatus.name(),
				Timestamp.from(now),
				caseId,
				expectedVersion);
		if (updated == 0) {
			throw Errors.badRequest(ReportCaseErrors.REPORT_CASE_VERSION_CONFLICT);
		}
	}

	/** Sets {@link InternalCaseStatus#WAITING_FOR_TRANSFER} only from routable pre-pending statuses. */
	public void beginWaitingForTransfer(UUID caseId, int expectedVersion) {
		Instant now = Instant.now();
		int updated = jdbc.update(
				"""
				UPDATE report_cases
				SET status = ?, version = version + 1, updated_at = ?
				WHERE id = ? AND version = ? AND deleted_at IS NULL
				  AND status IN (?, ?)
				""",
				InternalCaseStatus.WAITING_FOR_TRANSFER.name(),
				Timestamp.from(now),
				caseId,
				expectedVersion,
				InternalCaseStatus.VERIFYING.name(),
				InternalCaseStatus.TRANSFERRED_TO_INVESTIGATION.name());
		if (updated == 0) {
			Integer currentVersion = jdbc.queryForObject(
					"SELECT version FROM report_cases WHERE id = ? AND deleted_at IS NULL",
					Integer.class,
					caseId);
			if (currentVersion == null || currentVersion != expectedVersion) {
				throw Errors.badRequest(ReportCaseErrors.REPORT_CASE_VERSION_CONFLICT);
			}
			throw Errors.badRequest(RoutingErrors.ROUTING_INVALID_STATUS);
		}
	}

	public void restoreAfterInvestigationHandoffReject(
			UUID caseId, UUID fromUnitId, InternalCaseStatus statusBefore) {
		Instant now = Instant.now();
		int updated = jdbc.update(
				"""
				UPDATE report_cases
				SET status = ?, handling_unit_id = ?, version = version + 1, updated_at = ?
				WHERE id = ? AND status = ? AND deleted_at IS NULL
				""",
				statusBefore.name(),
				fromUnitId,
				Timestamp.from(now),
				caseId,
				InternalCaseStatus.WAITING_FOR_TRANSFER.name());
		if (updated == 0) {
			throw Errors.badRequest(RoutingErrors.ROUTING_INVALID_STATUS);
		}
	}

	public void acceptInvestigationHandoff(UUID caseId, UUID targetUnitId) {
		Instant now = Instant.now();
		int updated = jdbc.update(
				"""
				UPDATE report_cases
				SET status = ?, handling_unit_id = ?, auto_assigned = FALSE,
				    version = version + 1, updated_at = ?
				WHERE id = ? AND status = ? AND deleted_at IS NULL
				""",
				InternalCaseStatus.TRANSFERRED_TO_INVESTIGATION.name(),
				targetUnitId,
				Timestamp.from(now),
				caseId,
				InternalCaseStatus.WAITING_FOR_TRANSFER.name());
		if (updated == 0) {
			throw Errors.badRequest(RoutingErrors.ROUTING_INVALID_STATUS);
		}
	}

	public int routeToUnitQueue(
			UUID caseId,
			UUID targetUnitId,
			InternalCaseStatus postRouteStatus,
			Instant occurredAt) {
		return jdbc.update(
				"""
				UPDATE report_cases
				SET handling_unit_id = ?,
				    receiving_unit_id = COALESCE(receiving_unit_id, ?),
				    status = ?,
				    auto_assigned = FALSE,
				    version = version + 1,
				    updated_at = ?
				WHERE id = ? AND deleted_at IS NULL
				  AND (
				        handling_unit_id IS DISTINCT FROM ?
				        OR EXISTS (
				            SELECT 1
				            FROM case_assignments ca
				            WHERE ca.case_id = report_cases.id
				              AND ca.assignment_role = 'PRIMARY'
				              AND ca.removed_at IS NULL
				        )
				  )
				""",
				targetUnitId,
				targetUnitId,
				postRouteStatus.name(),
				Timestamp.from(occurredAt),
				caseId,
				targetUnitId);
	}

	public void routeToUnitQueueAfterRouting(
			UUID caseId,
			UUID targetUnitId,
			String wardCode,
			InternalCaseStatus postRouteStatus,
			Instant occurredAt) {
		int updated = jdbc.update(
				"""
				UPDATE report_cases
				SET handling_unit_id = ?,
				    ward_code = ?,
				    auto_assigned = FALSE,
				    status = ?,
				    version = version + 1,
				    updated_at = ?
				WHERE id = ? AND status = ? AND deleted_at IS NULL
				""",
				targetUnitId,
				wardCode,
				postRouteStatus.name(),
				Timestamp.from(occurredAt),
				caseId,
				InternalCaseStatus.WAITING_FOR_TRANSFER.name());
		if (updated == 0) {
			throw Errors.badRequest(RoutingErrors.ROUTING_INVALID_STATUS);
		}
	}

	public int claimUnassignedCase(
			UUID caseId,
			UUID officerId,
			UUID handlingUnitId,
			Instant occurredAt,
			InternalCaseStatus requiredStatus,
			InternalCaseStatus newStatus) {
		if (newStatus != null) {
			return jdbc.update(
					"""
					UPDATE report_cases
					SET status = ?,
					    auto_assigned = FALSE,
					    version = version + 1,
					    updated_at = ?
					WHERE id = ?
					  AND status = ?
					"""
					+ UnitQueueSql.UNASSIGNED_AT_HANDLING_UNIT_UPDATE
					+ """
					  AND deleted_at IS NULL
					""",
					newStatus.name(),
					Timestamp.from(occurredAt),
					caseId,
					requiredStatus.name(),
					handlingUnitId);
		}
		return jdbc.update(
				"""
				UPDATE report_cases
				SET auto_assigned = FALSE,
				    version = version + 1,
				    updated_at = ?
				WHERE id = ?
				  AND status = ?
				"""
				+ UnitQueueSql.UNASSIGNED_AT_HANDLING_UNIT_UPDATE
				+ """
				  AND deleted_at IS NULL
				""",
				Timestamp.from(occurredAt),
				caseId,
				requiredStatus.name(),
				handlingUnitId);
	}

	public int assignPrimaryOfficer(UUID caseId, UUID officerId, int expectedVersion, Instant updatedAt) {
		return jdbc.update(
				"""
				UPDATE report_cases
				SET auto_assigned = FALSE,
				    version = version + 1,
				    updated_at = ?
				WHERE id = ? AND version = ? AND deleted_at IS NULL
				""",
				Timestamp.from(updatedAt),
				caseId,
				expectedVersion);
	}

	public java.util.Optional<String> findCategoryCodeByCaseId(UUID caseId) {
		var codes = jdbc.query(
				"""
				SELECT cc.code FROM report_cases rc
				INNER JOIN crime_categories cc ON cc.id = rc.category_id
				WHERE rc.id = ? AND rc.deleted_at IS NULL
				""",
				(rs, rowNum) -> rs.getString("code"),
				caseId);
		return codes.stream().findFirst();
	}

	public long countBySubjectLookupKeys(java.util.List<String> subjectLookupKeys, PublicCaseStatus publicStatus) {
		CitizenListFilter filter = buildCitizenListFilter(subjectLookupKeys, publicStatus);
		Long count = jdbc.queryForObject(
				"SELECT COUNT(*) " + filter.fromClause() + filter.whereClause(),
				Long.class,
				filter.params().toArray());
		return count == null ? 0 : count;
	}

	/** Citizen list: scoped by {@code subject_lookup_key} from JWT, not client input. */
	public List<ReportCaseWithCategoryRow> findBySubjectLookupKeys(
			java.util.List<String> subjectLookupKeys,
			PublicCaseStatus publicStatus,
			SortDirection sortDirection,
			int offset,
			int limit) {
		CitizenListFilter filter = buildCitizenListFilter(subjectLookupKeys, publicStatus);
		List<Object> params = new ArrayList<>(filter.params());
		params.add(limit);
		params.add(offset);
		return jdbc.query(
				citizenListSelectSql()
						+ filter.fromClause()
						+ filter.whereClause()
						+ " ORDER BY rc.reported_at " + sortDirection.toSqlKeyword()
						+ " LIMIT ? OFFSET ?",
				CITIZEN_LIST_ROW_MAPPER,
				params.toArray());
	}

	public long countForOfficer(CurrentUser user, InternalReportCaseListFilter filter) {
		OfficerListQuery officerListQuery = buildOfficerListQuery(user, filter);
		Long count = jdbc.queryForObject(
				"SELECT COUNT(*) " + officerListQuery.fromClause() + officerListQuery.whereClause(),
				Long.class,
				officerListQuery.params().toArray());
		return count == null ? 0 : count;
	}

	public List<ReportCaseWithCategoryRow> findForOfficer(
			CurrentUser user,
			InternalReportCaseListFilter filter,
			InternalReportCaseSortKey sortKey,
			SortDirection sortDirection,
			int offset,
			int limit) {
		OfficerListQuery officerListQuery = buildOfficerListQuery(user, filter);
		List<Object> params = new ArrayList<>(officerListQuery.params());
		params.add(limit);
		params.add(offset);
		String orderBy = filter.unitQueueSort()
				? " ORDER BY COALESCE(rc.urgency_score, 0) DESC, rc.reported_at ASC"
				: buildOrderBy(sortKey, sortDirection);
		return jdbc.query(
				listSelectSql()
						+ officerListQuery.fromClause()
						+ officerListQuery.whereClause()
						+ orderBy
						+ " LIMIT ? OFFSET ?",
				LIST_ROW_MAPPER,
				params.toArray());
	}

	/** {@code reportedAt} is always the DESC tie-breaker for every other sort key. */
	private static String buildOrderBy(InternalReportCaseSortKey sortKey, SortDirection sortDirection) {
		String direction = sortDirection.toSqlKeyword();
		if (sortKey == InternalReportCaseSortKey.REPORTED_AT) {
			return " ORDER BY rc.reported_at " + direction;
		}
		String primaryColumn = switch (sortKey) {
			case CASE_CODE -> "rc.case_code";
			case URGENCY -> URGENCY_SORT_EXPRESSION;
			case STATUS -> STATUS_SORT_EXPRESSION;
			case CATEGORY -> "cc.name";
			case PRIMARY_OFFICER -> "au.username";
			case REPORTED_AT -> throw new IllegalStateException("handled above");
		};
		// urgency_level is nullable (chk_report_cases_urgency_level) and the ordinal CASE
		// expressions fall through to SQL NULL for any unmatched value; pin those rows to
		// the end regardless of direction instead of leaving their position DB-dependent.
		boolean ordinalExpression = sortKey == InternalReportCaseSortKey.STATUS || sortKey == InternalReportCaseSortKey.URGENCY;
		String nullsClause = ordinalExpression ? " NULLS LAST" : "";
		return " ORDER BY " + primaryColumn + " " + direction + nullsClause + ", rc.reported_at DESC";
	}

	private static OfficerListQuery buildOfficerListQuery(CurrentUser user, InternalReportCaseListFilter filter) {
		List<Object> params = new ArrayList<>();
		StringBuilder where = new StringBuilder(" WHERE rc.deleted_at IS NULL");

		appendAbacJurisdiction(user, where, params);
		appendOfficerListFilters(filter, where, params);

		return new OfficerListQuery(params, where.toString());
	}

	private static void appendOfficerListFilters(
			InternalReportCaseListFilter filter,
			StringBuilder where,
			List<Object> params) {
		if (filter.status() != null) {
			where.append(" AND rc.status = ?");
			params.add(filter.status().name());
		}
		if (filter.urgencyLevel() != null) {
			where.append(" AND rc.urgency_level = ?");
			params.add(filter.urgencyLevel().name());
		}
		if (filter.categoryCode() != null) {
			where.append(" AND cc.code = ?");
			params.add(filter.categoryCode());
		}
		if (filter.provinceCode() != null) {
			where.append(" AND rc.province_code = ?");
			params.add(filter.provinceCode());
		}
		if (filter.wardCode() != null) {
			where.append(" AND rc.ward_code = ?");
			params.add(filter.wardCode());
		}
		if (filter.reportedFrom() != null) {
			where.append(" AND rc.reported_at >= ?");
			params.add(Timestamp.from(filter.reportedFrom()));
		}
		if (filter.reportedTo() != null) {
			where.append(" AND rc.reported_at <= ?");
			params.add(Timestamp.from(filter.reportedTo()));
		}
		if (filter.primaryOfficerId() != null) {
			where.append(" AND pca.user_id = ?");
			params.add(filter.primaryOfficerId());
		}
		if (filter.unitQueue()) {
			where.append(UnitQueueSql.UNASSIGNED_AT_HANDLING_UNIT_LIST);
			params.add(filter.queueUnitId());
		}
		if (filter.searchText() != null) {
			String pattern = "%" + filter.searchText() + "%";
			where.append(" AND (LOWER(rc.case_code) LIKE LOWER(?) OR LOWER(rc.description) LIKE LOWER(?) OR LOWER(cc.name) LIKE LOWER(?))");
			params.add(pattern);
			params.add(pattern);
			params.add(pattern);
		}
	}

	/**
	 * ABAC: jurisdiction comes from JWT only — never from client filters.
	 * National scope: {@link CurrentUser#hasScopeAll()} ({@code ADMIN} or {@code ALL} jurisdiction).
	 */
	private static void appendAbacJurisdiction(CurrentUser user, StringBuilder where, List<Object> params) {
		if (user.hasScopeAll()) {
			return;
		}
		if (user.jurisdictions().isEmpty()) {
			where.append(" AND 1=0");
			return;
		}
		where.append(" AND (");
		for (int i = 0; i < user.jurisdictions().size(); i++) {
			if (i > 0) {
				where.append(" OR ");
			}
			where.append(JurisdictionMatcher.sqlPredicate("rc", user.jurisdictions().get(i), params));
		}
		where.append(')');
	}

	private static CitizenListFilter buildCitizenListFilter(
			java.util.List<String> subjectLookupKeys,
			PublicCaseStatus publicStatus) {
		if (subjectLookupKeys == null || subjectLookupKeys.isEmpty()) {
			throw new IllegalArgumentException("subjectLookupKeys must not be empty");
		}
		List<Object> params = new ArrayList<>();
		String placeholders = String.join(", ", java.util.Collections.nCopies(subjectLookupKeys.size(), "?"));
		params.addAll(subjectLookupKeys);
		StringBuilder where = new StringBuilder("""
				 WHERE ccl.subject_lookup_key IN (%s)
				   AND rc.deleted_at IS NULL
				""".formatted(placeholders));
		if (publicStatus != null) {
			List<String> internalStatuses = PublicStatusMapper.internalStatusNames(publicStatus);
			if (!internalStatuses.isEmpty()) {
				where.append(" AND rc.status IN (");
				where.append(String.join(", ", internalStatuses.stream().map(s -> "?").toList()));
				where.append(')');
				params.addAll(internalStatuses);
			}
		}
		return new CitizenListFilter(params, where.toString());
	}

	private static String citizenListSelectSql() {
		return """
				SELECT rc.id, rc.case_code, rc.category_id, rc.description,
				       rc.occurred_at, rc.reported_at, rc.status,
				       rc.has_weapon, rc.is_happening_now, rc.has_injured_people,
				       rc.urgency_score, rc.urgency_level, rc.urgency_status, rc.urgency_answers,
				       rc.province_code, rc.ward_code, rc.address_text,
				       rc.handling_unit_id, pca.user_id AS primary_officer_id, rc.receiving_unit_id, rc.version, rc.created_at,
				       cc.code AS category_code, cc.name AS category_name
				""";
	}

	private static String listSelectSql() {
		return """
				SELECT rc.id, rc.case_code, rc.category_id, rc.description,
				       rc.occurred_at, rc.reported_at, rc.status,
				       rc.has_weapon, rc.is_happening_now, rc.has_injured_people,
				       rc.urgency_score, rc.urgency_level, rc.urgency_status, rc.urgency_answers,
				       rc.province_code, rc.ward_code, rc.address_text,
				       rc.handling_unit_id, pca.user_id AS primary_officer_id, rc.receiving_unit_id, rc.version, rc.created_at,
				       cc.code AS category_code, cc.name AS category_name,
				       au.username AS primary_officer_username,
				       pu.name AS handling_unit_name,
				       ru.name AS receiving_unit_name
				""";
	}

	private static String listFromWithAssignmentSql() {
		return """
				 FROM report_cases rc
				 INNER JOIN crime_categories cc ON cc.id = rc.category_id
				 LEFT JOIN case_assignments pca
				   ON pca.case_id = rc.id
				  AND pca.assignment_role = 'PRIMARY'
				  AND pca.removed_at IS NULL
				 LEFT JOIN users au ON au.id = pca.user_id
				 LEFT JOIN police_units pu ON pu.id = rc.handling_unit_id
				 LEFT JOIN police_units ru ON ru.id = rc.receiving_unit_id
				""";
	}

	private static String citizenListFromSql() {
		return """
				 FROM report_cases rc
				 INNER JOIN citizen_case_links ccl ON ccl.case_id = rc.id
				 INNER JOIN crime_categories cc ON cc.id = rc.category_id
				 LEFT JOIN case_assignments pca
				   ON pca.case_id = rc.id
				  AND pca.assignment_role = 'PRIMARY'
				  AND pca.removed_at IS NULL
				""";
	}

	private static ReportCaseRow mapReportCaseRow(java.sql.ResultSet rs) throws java.sql.SQLException {
		return new ReportCaseRow(
				rs.getObject("id", UUID.class),
				rs.getString("case_code"),
				rs.getObject("category_id", UUID.class),
				rs.getString("description"),
				toInstant(rs.getTimestamp("occurred_at")),
				toInstant(rs.getTimestamp("reported_at")),
				rs.getString("status"),
				rs.getBoolean("has_weapon"),
				rs.getBoolean("is_happening_now"),
				rs.getBoolean("has_injured_people"),
				(Integer) rs.getObject("urgency_score"),
				rs.getString("urgency_level"),
				rs.getString("urgency_status"),
				rs.getString("urgency_answers"),
				rs.getString("province_code"),
				rs.getString("ward_code"),
				rs.getString("address_text"),
				rs.getObject("handling_unit_id", UUID.class),
				rs.getObject("primary_officer_id", UUID.class),
				rs.getObject("receiving_unit_id", UUID.class),
				rs.getInt("version"),
				toInstant(rs.getTimestamp("created_at")));
	}

	private static Instant toInstant(Timestamp timestamp) {
		return timestamp == null ? null : timestamp.toInstant();
	}

	private record OfficerListQuery(List<Object> params, String whereClause) {
		String fromClause() {
			return listFromWithAssignmentSql();
		}
	}

	private record CitizenListFilter(List<Object> params, String whereClause) {
		String fromClause() {
			return citizenListFromSql();
		}
	}

	public record NewReportCase(
			UUID id,
			String caseCode,
			UUID categoryId,
			String description,
			Instant occurredAt,
			Instant reportedAt,
			String status,
			int urgencyScore,
			String urgencyLevel,
			String urgencyStatus,
			String urgencyAnswersJson,
			String provinceCode,
			String wardCode,
			String addressText,
			double longitude,
			double latitude,
			UUID reporterIdentityId,
			int version,
			Instant createdAt,
			Instant updatedAt) {
	}
}
