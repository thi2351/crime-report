# Flyway migrations

Squashed from 18 incremental dev migrations:

| Version | File | Purpose |
|---------|------|---------|
| V1 | `V1__schema.sql` | Full PostgreSQL schema |
| V2 | `V2__reference_data.sql` | Categories + IAM catalog |
| V3 | `V3__dvhc_reference_data.sql` | Vietnam province/ward reference (~3.3k wards) |
| V4 | `V4__demo_seed.sql` | Local demo users, units, shifts (**not for production**) |

## Fresh local database

```powershell
cd infra
docker compose down -v
docker compose up -d postgres
# Flyway runs V1→V4 on empty DB when API starts
```

## Existing database (old V1–V18 chain)

Drop and recreate, or baseline at V4 after manual verification. Do not replay this chain on top of old Flyway history.

## Tests

Integration tests use H2 + Hibernate DDL. `TestMigrationSeedRunner` loads `V2__reference_data.sql` (IAM only) plus `db/test_demo_seed_h2.sql` — not V3/V4.
