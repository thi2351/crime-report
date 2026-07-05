# Local development secrets

Nothing in this repository should contain real credentials. Use environment variables or a gitignored `.env` file.

## Docker Compose (recommended)

```powershell
# From repo root (Windows)
.\infra\scripts\generate-local-env.ps1

cd infra
docker compose up --build
```

```bash
# Unix
chmod +x infra/scripts/generate-local-env.sh
./infra/scripts/generate-local-env.sh
cd infra && docker compose up --build
```

Or copy `infra/.env.example` to `infra/.env` and fill in values yourself (min 32 chars for `JWT_SECRET`; `ANONYMITY_DEK` = base64-encoded 32-byte AES key).

### Local URLs (full Docker stack)

| URL | Service |
|-----|---------|
| http://localhost:3000 | Frontend (crime-report UI) |
| http://localhost:3001 | Grafana (ops/admin only — edit dashboards; commanders use proxy embed) |
| http://localhost:8080 | Backend API |

Grafana PostgreSQL datasource (from inside the Grafana container): host **`postgres:5432`**, database **`report_case_db`**, credentials from `infra/.env`, SSL **disable**.

### Hybrid dev (frontend on host)

[infra/scripts/dev-local.ps1](infra/scripts/dev-local.ps1) runs **Vite on host port 3000** with Docker postgres/redis only. In that mode:

- Do **not** start the `frontend` compose service (it would conflict on port 3000).
- Start Grafana alone if needed: `cd infra && docker compose up -d grafana` (admin UI at http://localhost:3001 for dashboard editing only).

## Commander dashboard (Grafana proxy embed)

Commanders open **Bảng điều hành** at http://localhost:3000/internal/dashboard. The UI loads Grafana through the backend proxy — **not** by pointing the iframe at `:3001`.

Flow:

1. Browser (JWT) → `GET /api/internal/dashboard/grafana-embed-config` — scope derived via `InternalReportCaseLocationFilterPolicy` (`provinceId` / `wardId`).
2. Browser → `POST /api/internal/dashboard/grafana-session` — sets HttpOnly `GRAFANA_PROXY` cookie on path `/api/internal/dashboard/grafana`.
3. iframe → `GET /api/internal/dashboard/grafana/d/ffqt9q8wsc1s0c/crime-report-number?...` — proxy validates cookie, overwrites `var-provinceId` / `var-wardId`, forwards to internal Grafana with `X-WEBAUTH-USER`.

Scope matrix (demo users):

| User | Province | Ward | Pickers |
|------|----------|------|---------|
| `commander.national.demo` / `admin.demo` | all | all | province + ward |
| `commander.province.demo` / `commander.demo` | locked `12` | optional | ward only |
| `commander.ward.demo` | locked `12` | locked `7948` | none |

Direct http://localhost:3001 remains for **operators** to edit dashboards and datasource settings. Commanders should not rely on it for analytics.

Config (`application-local.yml` / `GRAFANA_INTERNAL_URL` in Docker): `app.grafana.internal-url` points at `http://grafana:3000` inside compose; public iframe base is `/api/internal/dashboard/grafana`.


Export the same variables before starting Spring Boot with profile `local`:

- `SPRING_DATASOURCE_PASSWORD`
- `JWT_SECRET` (min 32 characters)
- `ANONYMITY_DEK` (base64, 32 bytes decoded)

**Windows (recommended):** load `infra/.env` automatically:

```powershell
cd backend
.\run-local.ps1
```

Or manually:

```powershell
Get-Content ..\infra\.env | ForEach-Object {
  if ($_ -match '^\s*([^#=]+)=(.*)$') { Set-Item -Path "env:$($matches[1].Trim())" -Value $matches[2].Trim() }
}
.\mvnw spring-boot:run
```

Postgres must be listening on `localhost:5432` (start with `cd infra && docker compose up -d postgres redis`).

If you see `Could not resolve placeholder 'ANONYMITY_DEK'`, the env file was not loaded. If you see `Connection to localhost:5432 refused`, start Postgres first.

## Demo database users

Flyway seeds **bcrypt password hashes** for local/demo accounts. Plaintext passwords are **not** stored in git. Integration tests reference a shared test password in test sources only.

**Local password for all demo accounts:** `Password123!`

### Demo roster — TP.HCM (province `12`)

Five police units; all internal accounts use password `Password123!`.

| Unit code | Unit name | Ward | Duty officers (trực ban) | Investigators (điều tra) | Commander |
|-----------|-----------|------|--------------------------|--------------------------|-----------|
| `UNIT-W7948` | CAP Phường Bến Thành | 7948 | `officer.demo`, `officer.demo2` | `investigator.demo`, `investigator.demo2`, `investigator.demo3`, `investigator.demo4` | — |
| `UNIT-W2572` | CAP Phường Bàn Cờ | 2572 | `officer.banco` | `investigator.banco.social`, `investigator.banco.drugs` | — |
| `UNIT-W7692` | CAP Phường Sài Gòn | 7692 | `officer.saigon` | `investigator.saigon.cyber`, `investigator.saigon.economic` | — |
| `UNIT-W524` | CAP Phường Xóm Chiếu | 524 | `officer.ward524` | `investigator.ward524.social` | — |
| `UNIT-P12` | CATP TP.HCM | *(provincial)* | `officer.p12` | `investigator.p12.social`, `investigator.p12.drugs`, `investigator.p12.cyber`, `investigator.p12.economic` | `commander.demo` *(province scope — accepts escalations)* |

#### Every HCM police account

| Username | Role | Unit | Ward | Display name |
|----------|------|------|------|--------------|
| `officer.demo` | Duty officer | `UNIT-W7948` Bến Thành | 7948 | — |
| `officer.demo2` | Duty officer | `UNIT-W7948` Bến Thành | 7948 | — |
| `investigator.demo` | Investigator | `UNIT-W7948` Bến Thành | 7948 | — |
| `investigator.demo2` | Investigator | `UNIT-W7948` Bến Thành | 7948 | — |
| `investigator.demo3` | Investigator | `UNIT-W7948` Bến Thành | 7948 | — |
| `investigator.demo4` | Investigator | `UNIT-W7948` Bến Thành | 7948 | — |
| `officer.banco` | Duty officer | `UNIT-W2572` Bàn Cờ | 2572 | Trần Văn Bàn Cờ |
| `investigator.banco.social` | Investigator | `UNIT-W2572` Bàn Cờ | 2572 | — |
| `investigator.banco.drugs` | Investigator | `UNIT-W2572` Bàn Cờ | 2572 | — |
| `officer.saigon` | Duty officer | `UNIT-W7692` Sài Gòn | 7692 | Lê Thị Sài Gòn |
| `investigator.saigon.cyber` | Investigator | `UNIT-W7692` Sài Gòn | 7692 | — |
| `investigator.saigon.economic` | Investigator | `UNIT-W7692` Sài Gòn | 7692 | — |
| `officer.ward524` | Duty officer | `UNIT-W524` Xóm Chiếu | 524 | — |
| `investigator.ward524.social` | Investigator | `UNIT-W524` Xóm Chiếu | 524 | — |
| `officer.p12` | Duty officer | `UNIT-P12` CATP TP.HCM | — | Phạm Văn CATP |
| `investigator.p12.social` | Investigator | `UNIT-P12` CATP TP.HCM | — | — |
| `investigator.p12.drugs` | Investigator | `UNIT-P12` CATP TP.HCM | — | — |
| `investigator.p12.cyber` | Investigator | `UNIT-P12` CATP TP.HCM | — | — |
| `investigator.p12.economic` | Investigator | `UNIT-P12` CATP TP.HCM | — | — |
| `commander.demo` | Commander | `UNIT-P12` CATP TP.HCM | — | — |

**Headcount:** 20 HCM police (6 duty officers, 13 investigators, 1 commander).

**Other demo accounts**

| Username | Role | Notes |
|----------|------|--------|
| `citizen.demo`, `citizen.demo2`, `citizen.demo3` | Citizen | Report submission only |
| `admin.demo` | Admin | System-wide; not tied to a ward |

Sau khi thêm migration seed mới, reset DB local: `cd infra && docker compose down -v && docker compose up --build`.

### Demo flows (transfer / escalation)

| Flow | Login | Action |
|------|-------|--------|
| Sai phường | `officer.demo` | Điều chỉnh đơn vị phụ trách → phường khác → `officer.ward524` tiếp nhận |
| Chuyển điều tra | `officer.demo` | Chuyển sang điều tra → chọn `UNIT-W7948` (4 ĐTV trực) → auto-gán một trong `investigator.demo`–`demo4` theo tải |
| Chuyển cấp tỉnh (xác minh) | `officer.demo` | Điều chỉnh → CATP TP.HCM → `commander.demo` chấp nhận; sau accept auto-gán `officer.p12` |
| Chuyển cấp tỉnh (điều tra) | `investigator.demo` | Điều chỉnh → CATP TP.HCM → gán `investigator.p12.*` |

**Production:** do not rely on demo seed migrations; provision users separately and rotate all secrets.

## Grafana demo data

**Documentation**

- [Database structure](_bmad-output/docs/database-structure.md) — schema reference for `report_case_db`
- [Dashboard visualization brainstorm](_bmad-output/docs/grafana-dashboard-visualization-brainstorm.md) — panel ideas, MoSCoW priorities, starter queries

After Flyway has seeded demo users (`V4`/`V5`) and the stack is running, load historical cases and duty shifts for Grafana dashboards:

```powershell
# From repo root (Windows)
.\infra\scripts\seed-grafana-demo.ps1
```

```bash
# Unix
chmod +x infra/scripts/seed-grafana-demo.sh
./infra/scripts/seed-grafana-demo.sh
```

This is **idempotent**: rerunning removes prior `GRF-*` cases and `e0000002-*` duty shifts, then reinserts. Each seeded case includes a full **`case_status_histories`** + **`case_events`** lifecycle. **Resolved cases** use two paths: ~68% close at ward (`VERIFYING→RESOLVED`), ~32% via investigation (`VERIFYING→TRANSFERRED→RESOLVED`). Open **`TRANSFERRED`** cases stop at handoff.

| Dataset | Count | Notes |
|---------|------:|-------|
| `report_cases` (`GRF-*`) | ~3,400 | 2024–2026 TP.HCM; RMO block 10–20/day from prev-month day 1 → anchor |
| `duty_shifts` (historical + recent) | ~548 | Monthly blocks 2024-01 → 2026-06 plus ~300 shifts over recent month |
| `new_backlog_over_24h` | ~15–40 | `NEW` and reported >24h before anchor (see query below) |
| `open_cases_total` | ~250–350 | Not `RESOLVED`/`SPAM` |

Options:

- `-AnchorDate "2026-07-02T15:30:00+07:00"` — override anchor (default: 1 hour before seed time, `Asia/Ho_Chi_Minh`)
- `-NoReset` / `--no-reset` — append without deleting existing `GRF-*` rows

Grafana PostgreSQL datasource: host **`postgres:5432`**, database **`report_case_db`**, user/password from `infra/.env`, SSL **disable**.

Example panel queries (time-series panels: use **daily** `date_trunc`, not monthly). More panel ideas and SQL: [dashboard brainstorm](_bmad-output/docs/grafana-dashboard-visualization-brainstorm.md#query-patterns-appendix).

```sql
-- Crime Category Case Trend (categories + total, 1 point per day)
WITH daily_category_cases AS (
  SELECT
    date_trunc('day', rc.reported_at AT TIME ZONE 'Asia/Ho_Chi_Minh') AS time,
    cc.code AS metric,
    COUNT(*)::double precision AS cases
  FROM report_cases rc
  JOIN crime_categories cc ON cc.id = rc.category_id
  WHERE rc.case_code LIKE 'GRF-%'
    AND rc.deleted_at IS NULL
    AND cc.deleted_at IS NULL
    AND $__timeFilter(rc.reported_at)
  GROUP BY 1, cc.code
),
daily_total_cases AS (
  SELECT
    date_trunc('day', rc.reported_at AT TIME ZONE 'Asia/Ho_Chi_Minh') AS time,
    'Total cases' AS metric,
    COUNT(*)::double precision AS cases
  FROM report_cases rc
  JOIN crime_categories cc ON cc.id = rc.category_id
  WHERE rc.case_code LIKE 'GRF-%'
    AND rc.deleted_at IS NULL
    AND cc.deleted_at IS NULL
    AND $__timeFilter(rc.reported_at)
  GROUP BY 1
)
SELECT time, metric, cases
FROM daily_category_cases
UNION ALL
SELECT time, metric, cases
FROM daily_total_cases
ORDER BY time, metric;
```

Panel: Format **Time series**, Min interval **1d**. Dashboard time range e.g. **Last 90 days**.

```sql
-- Total cases per day only (single series)
SELECT
  date_trunc('day', reported_at AT TIME ZONE 'Asia/Ho_Chi_Minh') AS "time",
  COUNT(*)::double precision AS value
FROM report_cases
WHERE case_code LIKE 'GRF-%'
  AND deleted_at IS NULL
  AND $__timeFilter(reported_at)
GROUP BY 1
ORDER BY 1;

-- Cases per month (bar chart only — not for trend lines)
SELECT date_trunc('month', reported_at AT TIME ZONE 'Asia/Ho_Chi_Minh') AS month, count(*)
FROM report_cases
WHERE case_code LIKE 'GRF-%'
  AND deleted_at IS NULL
GROUP BY 1 ORDER BY 1;

-- By category
SELECT cc.code, cc.name, count(*)
FROM report_cases rc
JOIN crime_categories cc ON cc.id = rc.category_id
WHERE rc.case_code LIKE 'GRF-%'
GROUP BY cc.code, cc.name;

-- By urgency (last 24h window)
SELECT urgency_level, count(*)
FROM report_cases
WHERE case_code LIKE 'GRF-%'
  AND reported_at >= now() - INTERVAL '24 hours'
GROUP BY urgency_level;

-- NEW backlog: still NEW and reported more than 24h ago (SLA breach / tồn đọng)
SELECT COUNT(*)::double precision AS value
FROM report_cases rc
WHERE rc.case_code LIKE 'GRF-%'
  AND rc.deleted_at IS NULL
  AND rc.status = 'NEW'
  AND rc.reported_at < now() - INTERVAL '24 hours';

-- Fresh intake: NEW in the last 24h (not backlog)
SELECT COUNT(*)::double precision AS value
FROM report_cases rc
WHERE rc.case_code LIKE 'GRF-%'
  AND rc.deleted_at IS NULL
  AND rc.status = 'NEW'
  AND rc.reported_at >= now() - INTERVAL '24 hours';

-- Transition duration table (dashboard time range: Last 90 days or wider)
WITH milestones AS (
  SELECT
    rc.id AS case_id,
    rc.reported_at,
    MIN(csh.changed_at) FILTER (WHERE csh.to_status = 'VERIFYING') AS verifying_at,
    MIN(csh.changed_at) FILTER (WHERE csh.to_status = 'TRANSFERRED_TO_INVESTIGATION') AS transferred_at,
    MIN(csh.changed_at) FILTER (WHERE csh.to_status = 'RESOLVED') AS resolved_at
  FROM report_cases rc
  LEFT JOIN case_status_histories csh ON csh.case_id = rc.id
  WHERE rc.deleted_at IS NULL AND rc.case_code LIKE 'GRF-%'
  GROUP BY rc.id, rc.reported_at
),
transition_durations AS (
  SELECT 'Mới -> Đang xác minh' AS transition_name, verifying_at AS completed_at,
    EXTRACT(EPOCH FROM (verifying_at - reported_at)) / 60.0 AS duration_minutes
  FROM milestones WHERE verifying_at IS NOT NULL AND verifying_at >= reported_at
  UNION ALL
  SELECT 'Đang xác minh -> Đã xử lý', resolved_at,
    EXTRACT(EPOCH FROM (resolved_at - verifying_at)) / 60.0
  FROM milestones
  WHERE verifying_at IS NOT NULL AND resolved_at IS NOT NULL AND transferred_at IS NULL
    AND resolved_at >= verifying_at
  UNION ALL
  SELECT 'Đang xác minh -> Đang điều tra', transferred_at,
    EXTRACT(EPOCH FROM (transferred_at - verifying_at)) / 60.0
  FROM milestones
  WHERE verifying_at IS NOT NULL AND transferred_at IS NOT NULL AND transferred_at >= verifying_at
  UNION ALL
  SELECT 'Đang điều tra -> Đã xử lý', resolved_at,
    EXTRACT(EPOCH FROM (resolved_at - transferred_at)) / 60.0
  FROM milestones
  WHERE transferred_at IS NOT NULL AND resolved_at IS NOT NULL AND resolved_at >= transferred_at
),
filtered AS (SELECT * FROM transition_durations WHERE $__timeFilter(completed_at))
SELECT transition_name AS "Giai đoạn", COUNT(*) AS "Số case",
  ROUND(AVG(duration_minutes)::numeric, 2) AS "Trung bình (phút)",
  ROUND(percentile_cont(0.5) WITHIN GROUP (ORDER BY duration_minutes)::numeric, 2) AS "Trung vị (phút)"
FROM filtered GROUP BY transition_name;
```

## Before pushing to GitHub

- Confirm `infra/.env` is not tracked (`git status`).
- Never commit AWS keys, JWT secrets, DEKs, or production DB passwords.
- If secrets were ever committed, rotate them and rewrite git history before pushing.
