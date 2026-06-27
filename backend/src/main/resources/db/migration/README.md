# Flyway migrations

Squashed from 18 incremental dev migrations:

| Version | File | Purpose |
|---------|------|---------|
| V1 | `V1__schema.sql` | Full PostgreSQL schema |
| V2 | `V2__reference_data.sql` | Categories + IAM catalog |
| V3 | `V3__dvhc_reference_data.sql` | Vietnam province/ward reference (~3.3k wards) |
| V4 | `V4__demo_seed.sql` | Local demo users, Bến Thành + Xóm Chiếu units/shifts (**not for production**) |
| V5 | `V5__demo_regional_roster.sql` | HCM regional roster + CATP `officer.p12` (**not for production**) |
| V6 | `V6__case_events.sql` | Case event timeline table + backfill from status/dispatch/routing history |
| V10 | `V10__police_unit_taxonomy.sql` | Police unit `unit_level`, `parent_unit_id`, normalized `unit_type` (GENERAL_POLICE / INVESTIGATION_OFFICE) |
| V11 | `V11__police_unit_crime_categories.sql` | Unit–crime category junction + PA05/CID demo investigation units |
| V12 | `V12__case_handling_receiving_columns.sql` | `report_cases`: `handling_unit_id`, `primary_officer_id`, `receiving_unit_id` (rename from `assigned_*`) |

## Fresh local database

```powershell
cd infra
docker compose down -v
docker compose up -d postgres
# Flyway runs V1→V12 on empty DB when API starts
```

## Existing database (old V1–V18 chain)

Drop and recreate, or baseline at V4 after manual verification. Do not replay this chain on top of old Flyway history.

## Tests

Integration tests use H2 + Hibernate DDL. `TestMigrationSeedRunner` loads `V2__reference_data.sql` (IAM only) plus `db/test_demo_seed_h2.sql` — not V3/V4.
