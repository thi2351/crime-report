# Local development

## Before you start

| Need | Version |
|---|---|
| Docker Desktop | Current |
| Java | 17, the version in `backend/pom.xml`. A newer JDK can run the build |
| Node.js | 20 or newer |

The backend uses the `local` profile when started from Docker or `run-local.ps1`, `test` under Maven, and `prod` in the production image. There is no separate worker process.

To add a migration, create `backend/src/main/resources/db/migration/V{n}__description.sql`. The next free number is V31. Flyway applies it when the backend starts. Do not edit a migration that has already been applied; add a new one.

| Task | Command |
|---|---|
| Backend tests | `cd backend` then `.\mvnw.cmd test` on Windows, or `./mvnw test` |
| Frontend production build | `cd frontend` then `npm ci` then `npm run build` |

PostgreSQL and Redis tests are skipped when Docker is not running.

There are two ways to run the app:

- **Full Docker stack:** everything runs in containers. Use this to try the app.
- **Hybrid:** PostgreSQL and Redis run in Docker. The backend and the frontend run on your machine. Use this for daily coding.

## Create `infra/.env`

Secrets are not in git. A script generates random values for local use.

```powershell
# Windows, from the repo root. Use PowerShell 7 (pwsh), not Windows PowerShell 5.1.
.\infra\scripts\generate-local-env.ps1
```

```bash
# Unix, from the repo root
bash infra/scripts/generate-local-env.sh
```

The script stops if `infra/.env` already exists. You can also copy `infra/.env.example` to `infra/.env` and fill it in yourself. `JWT_SECRET` needs at least 32 characters. `ANONYMITY_DEK` is a base64-encoded 32-byte key.

If you generate a new file while an old database volume exists, the database password no longer matches. Reset the database as described below.

## Full Docker stack

```bash
cd infra
docker compose up --build
```

| URL | Service |
|-----|---------|
| http://localhost | Frontend |
| http://localhost/api | Backend API, through the frontend's nginx |

Port 80 is the only published port. The backend (8080), PostgreSQL (5432), Redis (6379) and Grafana (3000) are reachable only from other containers.

The first start takes longer, because Flyway creates the schema and loads the demo data.

To reset the database, for example after changing a migration:

```bash
cd infra
docker compose down -v
docker compose up --build
```

`down -v` deletes all local data.

## Hybrid: backend and frontend on your machine

The scripts expect PostgreSQL on `localhost:5432` and Redis on `localhost:6379`. No compose file in the repository publishes these ports, so publish them yourself first.

**1. Create `infra/docker-compose.override.yml`.** This is a personal file. Git does not ignore it, so do not commit it.

```yaml
services:
  postgres:
    ports:
      - "127.0.0.1:5432:5432"
  redis:
    ports:
      - "127.0.0.1:6379:6379"
  grafana:
    ports:
      - "127.0.0.1:3001:3000"
```

**2. Start the containers.** Do this before you run a script. Compose reads the override file only when it is called without `-f`, and the Windows scripts call it with `-f`.

```bash
cd infra
docker compose stop backend-api frontend
docker compose up -d postgres redis
```

**3. Install the frontend packages once.**

```bash
cd frontend
npm ci
```

**4. Start the backend and the frontend.** From the repo root:

```powershell
# Windows, in pwsh. Opens one terminal for each.
.\infra\scripts\dev-local.ps1
```

```bash
# Unix
bash infra/scripts/dev-local.sh
```

| URL | Service |
|-----|---------|
| http://localhost:3000 | Frontend (Vite). It forwards `/api` to port 8080 |
| http://localhost:8080 | Backend API |

Uploaded evidence is stored in `storage/evidence` at the repo root.

### Start only the backend

The backend needs these variables from `infra/.env`: `SPRING_DATASOURCE_PASSWORD`, `JWT_SECRET`, `ANONYMITY_DEK` and `SUBJECT_LOOKUP_PEPPER`. On Windows, `run-local.ps1` loads the file for you:

```powershell
cd backend
.\run-local.ps1
```

On Unix, load it yourself:

```bash
cd backend
set -a; source ../infra/.env; set +a
./mvnw spring-boot:run
```

Then start the frontend with `npm run dev` in `frontend/`.

### Common errors

| Error | Cause |
|-------|-------|
| `Could not resolve placeholder 'ANONYMITY_DEK'` | The variables from `infra/.env` were not loaded |
| `Connection to localhost:5432 refused` | PostgreSQL is not running, or its port is not published (steps 1 and 2) |
| `Postgres did not become ready in time` | Same cause, reported by `dev-local.ps1` |
| Port 8080 is already in use | Another backend is running. Stop it, or run `docker compose stop backend-api frontend` in `infra/` |

### Optional tools

`infra/docker-compose.local.yml` adds pgAdmin (port 5050), MailHog (1025 and 8025) and LocalStack (4566):

```bash
cd infra
docker compose -f docker-compose.yml -f docker-compose.local.yml up -d pgadmin
```

It does not publish PostgreSQL or Redis.

## Commander dashboard (Grafana)

Commanders and administrators open **Bảng điều hành** at http://localhost/internal/dashboard. The page shows Grafana in an iframe. The browser reaches Grafana only through the backend:

1. `GET /api/internal/dashboard/grafana-embed-config` returns the province and ward the user may see.
2. `POST /api/internal/dashboard/grafana-session` sets the HttpOnly cookie `GRAFANA_PROXY`. It is valid for one hour.
3. The iframe loads `/api/internal/dashboard/grafana/...`. The backend checks the cookie, forces the province and ward filters, and forwards the request to Grafana.

| User | Province | Ward | Pickers |
|------|----------|------|---------|
| `admin.demo` | all | all | province + ward |
| `commander.demo` | locked to `12` | optional | ward only |

A commander with ward scope has both filters locked. There is no demo user for that case.

To edit dashboards, open Grafana directly. This needs the `grafana` port from the override file above:

```bash
cd infra
docker compose up -d grafana
```

Grafana is then at http://localhost:3001. The login is `admin` / `admin`, unless you set `GRAFANA_ADMIN_USER` and `GRAFANA_ADMIN_PASSWORD`. The data source and the dashboard are loaded from `infra/grafana/provisioning`.

In hybrid mode, Grafana still builds its links for http://localhost. If the embedded dashboard does not load on port 3000, set `PUBLIC_BASE_URL=http://localhost:3000` in `infra/.env` and recreate the `grafana` container. This setup has not been tested.

## Demo database users

Flyway creates the demo accounts with bcrypt password hashes.

**Local password for all demo accounts:** `Password123!`

**The demo duty shifts end on 2027-01-01 at 00:00 UTC.** Officers and investigators must be on duty to claim a case, and an investigation unit needs an investigator on duty to accept a handoff. After that date, log in as `commander.demo` or `admin.demo` and add new shifts at http://localhost/internal/roster.

### Demo roster — TP.HCM (province `12`)

The five original police units:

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

### Investigation units

The tables above show each investigator's original unit. Later migrations add investigation units and move some investigators' shifts to them:

| Unit code | Handles | Investigator on shift |
|-----------|---------|-----------------------|
| `UNIT-INV-W7948` | Ward 7948 | `investigator.demo3` |
| `UNIT-INV-W2572` | Ward 2572 | `investigator.banco.social` |
| `UNIT-INV-W7692` | Ward 7692 | `investigator.saigon.cyber` |
| `UNIT-INV-W524` | Ward 524 | `investigator.ward524.social` |
| `UNIT-PA05` | Cybercrime, province 12 | `investigator.p12.cyber` |
| `UNIT-CID-P12` | Drugs and economic crime, province 12 | `investigator.p12.drugs` |

Only `investigator.demo3` and `investigator.p12.cyber` also have the matching jurisdiction. Use `UNIT-INV-W7948` or `UNIT-PA05` to demo a handoff from start to finish.

### Demo flows

New cases go to a unit queue. Nobody is assigned until an officer claims the case. For the flows below, submit a report in ward 7948 (Bến Thành), then log in as `officer.demo` and claim it. Do not report the incident as still happening. A case that is still happening and scores as critical goes to the provincial unit `UNIT-P12` instead.

| Flow | Request | Who accepts | What happens next |
|------|---------|-------------|-------------------|
| Sai phường | `officer.demo`: Điều chỉnh đơn vị phụ trách → `UNIT-W524` | `officer.ward524` | `commander.demo` assigns an officer |
| Chuyển điều tra | `officer.demo`: Chuyển sang điều tra → `UNIT-INV-W7948` | `investigator.demo3` | `investigator.demo3` claims the case (Nhận điều tra) |
| Chuyển cấp tỉnh (xác minh) | `officer.demo`: Điều chỉnh đơn vị phụ trách → `UNIT-P12` | `commander.demo` or `officer.p12` | `commander.demo` assigns an officer |
| Chuyển cấp tỉnh (điều tra) | The investigator on the case: Điều chỉnh đơn vị phụ trách → `UNIT-P12` | `commander.demo` or `officer.p12` | `investigator.p12.social` or `investigator.p12.economic` claims the case |

In the first and third flow the case is `VERIFYING` without an officer. The claim button does not work for that status, so a commander has to assign someone under **Đội xử lý** → **Đổi phụ trách chính**. If the list is empty, enter the user id:

| Username | User id |
|----------|---------|
| `officer.ward524` | `b0000001-0000-4000-8000-00000000000a` |
| `officer.p12` | `b0000001-0000-4000-8000-000000000020` |

**Production:** do not use the demo accounts. Create users separately and use new secrets.

## Grafana demo data

This script loads past cases and duty shifts for the dashboard. Start the stack first and wait until the backend has run the migrations.

```powershell
# Windows, from the repo root
.\infra\scripts\seed-grafana-demo.ps1
```

```bash
# Unix, from the repo root
bash infra/scripts/seed-grafana-demo.sh
```

You can run it again. It first deletes the `GRF-*` cases and every duty shift whose id is `e0000002-...` or higher, then inserts new data. Shifts that you added by hand have random ids, so some of them can be deleted too.

Each case gets a full history in `case_events`. About two thirds of the resolved cases are closed at the ward. The others go through investigation.

| Dataset | Approximate count | Notes |
|---------|------:|-------|
| `report_cases` (`GRF-*`) | 3,400 | From 2024 up to the anchor date |
| `duty_shifts` | 548 | Monthly shifts from 2024-01 to 2026-06, plus about 300 recent ones |
| `NEW` for more than 24 hours | 15–40 | See the backlog query below |
| Open cases | 250–350 | Not `RESOLVED` or `SPAM` |

The script prints the real numbers when it finishes.

| Windows | Unix | Meaning |
|---------|------|---------|
| `-AnchorDate "2026-07-02T15:30:00+07:00"` | `--anchor-date "2026-07-02T15:30:00+07:00"` | End date of the data. Default: one hour ago |
| `-NoReset` | `--no-reset` | Keep the existing `GRF-*` rows |

### Example panel queries

For time-series panels, group by day, set the format to **Time series** and the minimum interval to **1d**. A range such as **Last 90 days** works well.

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
    MIN(ce.created_at) FILTER (WHERE ce.payload->>'toStatus' = 'VERIFYING') AS verifying_at,
    MIN(ce.created_at) FILTER (WHERE ce.payload->>'toStatus' = 'TRANSFERRED_TO_INVESTIGATION') AS transferred_at,
    MIN(ce.created_at) FILTER (WHERE ce.payload->>'toStatus' = 'RESOLVED') AS resolved_at
  FROM report_cases rc
  LEFT JOIN case_events ce ON ce.case_id = rc.id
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

## Before you push

- Check with `git status` that `infra/.env` and `infra/docker-compose.override.yml` are not staged.
- Never commit AWS keys, JWT secrets, encryption keys or production passwords.
- If a secret was ever committed, replace it and rewrite the git history before you push.
