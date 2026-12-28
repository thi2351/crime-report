# Flyway migrations

V1 to V6 replace an older chain of 18 development migrations. There is no V7, V8 or V9.

| Version | File | Purpose |
|---------|------|---------|
| V1 | `V1__schema.sql` | Base PostgreSQL schema |
| V2 | `V2__reference_data.sql` | Categories, roles and permissions |
| V3 | `V3__dvhc_reference_data.sql` | Vietnam province and ward reference data (~3.3k wards) |
| V4 | `V4__demo_seed.sql` | Demo users, Bến Thành + Xóm Chiếu units and shifts (**not for production**) |
| V5 | `V5__demo_regional_roster.sql` | HCM regional roster + CATP `officer.p12` (**not for production**) |
| V6 | `V6__case_events.sql` | Case event timeline table, filled from status, dispatch and routing history |
| V10 | `V10__police_unit_taxonomy.sql` | Police unit `unit_level`, `parent_unit_id`, normalized `unit_type` (GENERAL_POLICE / INVESTIGATION_OFFICE) |
| V11 | `V11__police_unit_crime_categories.sql` | Links units to crime categories. Adds the demo units PA05 and CID and moves demo shifts to them |
| V12 | `V12__case_handling_receiving_columns.sql` | `report_cases`: `handling_unit_id`, `primary_officer_id`, `receiving_unit_id` (renamed from `assigned_*`) |
| V13 | `V13__case_assignments.sql` | `case_assignments` table for the officers on a case |
| V14 | `V14__evidence_friendly_id.sql` | Readable `friendly_evidence_id` for evidence files |
| V15 | `V15__backfill_unit_queue_routing.sql` | Puts existing open cases in a unit queue |
| V16 | `V16__ward_investigation_offices.sql` | `INVESTIGATION` routing type. Adds demo ward investigation offices and moves demo shifts to them |
| V17 | `V17__case_notes.sql` | `case_notes` and `case_note_versions` |
| V18 | `V18__case_closure_results.sql` | `case_closure_results` and `case_closure_attachments` |
| V19 | `V19__unit_shift_permissions.sql` | Permissions for duty shifts |
| V20 | `V20__anonymity_acknowledged_at.sql` | `anonymity_acknowledged_at` column (dropped in V27) |
| V21 | `V21__duty_officer_case_lock_permission.sql` | Case lock permission for duty officers |
| V22 | `V22__urgency_scoring_config.sql` | Category base scores, criterion weights and urgency level thresholds |
| V23 | `V23__dynamic_urgency_scoring.sql` | Criterion details, criteria per category, and the citizen's answers in `urgency_answers` |
| V24 | `V24__duty_shift_no_overlap.sql` | A user cannot have overlapping duty shifts |
| V25 | `V25__case_events_outbox.sql` | `case_events.published_at`, used to send live updates |
| V26 | `V26__unit_notifications.sql` | `unit_notifications` table (dropped in V30) |
| V27 | `V27__schema_cleanup_phase1.sql` | Drops unused tables and columns, including `case_status_histories`, `unit_shifts` and `primary_officer_id`. Adds checks and foreign keys, and allows one active primary officer per case |
| V28 | `V28__ward_province_referential_integrity.sql` | Foreign keys for province and ward codes, stored as integers |
| V29 | `V29__ward_province_string_fk.sql` | Changes these codes back to text and keeps the foreign keys |
| V30 | `V30__drop_unit_notifications.sql` | Drops `unit_notifications` |

V11 and V16 also contain demo units, so V4 and V5 are not the only files with demo data.

## Fresh local database

```powershell
cd infra
docker compose down -v
docker compose up --build
```

`down -v` deletes all local data. Flyway then runs V1 to V30 when the backend starts.

## Existing database (old V1–V18 chain)

Drop and recreate it, or baseline at V4 after manual verification. Do not replay this chain on top of old Flyway history.

## Tests

Most integration tests use H2, with tables created by Hibernate. `TestMigrationSeedRunner` then loads:

- from this folder: V2, V19 and V21
- from `backend/src/test/resources/db`: `V22__urgency_scoring_test_h2.sql`, `V23__dynamic_urgency_scoring_test_h2.sql` and `test_demo_seed_h2.sql`

Tests that extend `AbstractPostgresIntegrationTest` run the real migrations in a PostGIS container. They are skipped when Docker is not available.
