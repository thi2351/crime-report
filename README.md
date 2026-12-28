# Crime Report

Citizens report crimes and public-order incidents online and follow their progress. Police units receive, verify, investigate and close the cases.

- What the app does: [APP-OVERVIEW.md](APP-OVERVIEW.md)
- Local setup, demo accounts and troubleshooting: [LOCAL-DEV.md](LOCAL-DEV.md)
- Backend package layout: [backend/MODULE-LAYOUT.md](backend/MODULE-LAYOUT.md)
- Database migrations: [backend/src/main/resources/db/migration/README.md](backend/src/main/resources/db/migration/README.md)

Design specs live in a local, untracked SpecKit baseline. Start at `docs/index.md`, which points at `specs/000-crime-report/`. A fresh clone does not contain those files.

## Stack

| Layer | Tech |
|---|---|
| Backend | Java 17, Spring Boot 4.0.6, modular monolith with command and query handlers |
| Database | PostgreSQL 16 + PostGIS 3.4, Flyway migrations |
| Files | Local filesystem (development) or AWS S3 (production) |
| Edit locks | Redis 7 |
| Live updates | Server-sent events, fed by the `case_events` table |
| Dashboard | Grafana 13.1.0, embedded through a backend proxy |
| Frontend | React 19, TypeScript 5.8, Vite 6 |

Run only one backend instance. Live updates are sent from memory, so a second instance would miss some of them.

## Structure

```text
crime-report/
├── backend/             # Spring Boot API
├── frontend/            # React app, served by nginx in Docker
├── infra/               # Docker Compose files, Grafana provisioning, scripts
├── docker-compose.yml   # Includes infra/docker-compose.yml
├── APP-OVERVIEW.md
└── LOCAL-DEV.md
```

## Backend modules

The modules are in `backend/src/main/java/com/crime_report/modules`.

| Module | Responsibility |
|---|---|
| `auth` | Accounts, login, JWT, roles, permissions and jurisdictions |
| `reportCase` | Case lifecycle, unit queue, claiming, transfers, notes, closure, categories, live updates |
| `evidence` | Evidence upload, confirmation and storage (local or S3) |
| `anonymity` | Encryption of the reporter's identity |
| `urgencyscoring` | Internal urgency score, configurable by an administrator |
| `dispatch` | Duty shifts, dispatch matrix and dispatch audit |
| `caselocking` | Edit lock in Redis: acquire, heartbeat, release |
| `location` | Province and ward reference data |
| `dashboard` | Grafana session and proxy |

## Quick start

You need Docker and, on Windows, PowerShell 7 (`pwsh`). Secrets are not in git, so generate a local `infra/.env` first.

```powershell
# Windows, from the repo root, in pwsh
.\infra\scripts\generate-local-env.ps1
docker compose up --build
```

```bash
# Unix, from the repo root
bash infra/scripts/generate-local-env.sh
docker compose up --build
```

- App: http://localhost
- API: http://localhost/api

Port 80 is the only published port. To run the backend or the frontend on your own machine, see [LOCAL-DEV.md](LOCAL-DEV.md).

## Backend images

| Image | Dockerfile | Spring profile | Evidence storage |
|---|---|---|---|
| Development | `backend/Dockerfile.dev` | `local` | Local files in `/data/evidence` |
| Production | `backend/Dockerfile.prod` | `prod` | AWS S3 |

The default compose stack builds the development image. To build the production image:

```bash
docker build -f backend/Dockerfile.prod -t crime-report-backend:prod backend/
```

`infra/docker-compose.prod.example.yml` is an example that runs the production image with PostgreSQL and Redis. It has no frontend and no Grafana. Copy `infra/.env.prod.example` to `infra/.env.prod` and fill it in before you use it.

## Evidence storage config

| Variable | Meaning |
|---|---|
| `APP_EVIDENCE_STORAGE_MODE` | `local` or `s3` |
| `APP_EVIDENCE_STORAGE_LOCAL_BASE_PATH` | Folder for local files. `/data/evidence` in Docker |
| `APP_EVIDENCE_STORAGE_LOCAL_PUBLIC_BASE_URL` | Optional prefix for local upload URLs. Empty by default, so the URLs are relative |
| `APP_EVIDENCE_STORAGE_S3_REGION`, `APP_EVIDENCE_STORAGE_S3_BUCKET` | Required for `s3` |
| `APP_EVIDENCE_STORAGE_S3_ENDPOINT_OVERRIDE` | Optional, for S3-compatible services |

AWS credentials come from the default AWS provider chain, for example an IAM role. The other production variables are listed in `infra/.env.prod.example`.

## Main API routes

This is a selection. The controllers in each module are the full list.

| Method | Path | Purpose |
|---|---|---|
| POST | `/api/auth/register`, `/api/auth/login`, `/api/auth/refresh` | Accounts and tokens |
| GET | `/api/public/categories`, `/api/public/provinces`, `/api/public/wards` | Reference data |
| POST, GET | `/api/citizen/report-cases` | Submit a report, list own reports |
| GET | `/api/citizen/report-cases/{caseCode}` | One of the citizen's own reports |
| POST | `/api/citizen/evidences/by-case/{caseCode}/initiate` | Start an evidence upload |
| GET | `/api/internal/report-cases` | Cases the officer may see |
| POST | `/api/internal/report-cases/{caseId}/claim` | Take a case from the unit queue |
| PATCH | `/api/internal/report-cases/{caseId}/status` | Change the status |
| POST | `/api/internal/report-cases/{caseId}/routing-requests` | Ask to transfer or escalate |
| POST | `/api/internal/report-cases/{caseId}/investigation-handoff-requests` | Ask to hand over to investigation |
| POST | `/api/internal/routing-requests/{routingRequestId}/accept`, `/reject` | Answer a request |
| GET, POST, DELETE | `/api/internal/report-cases/{caseId}/lock` | Read, acquire or release the edit lock |
| POST | `/api/internal/report-cases/{caseId}/lock/heartbeat` | Keep the edit lock |
| GET | `/api/internal/live-notifications` | Live updates (server-sent events) |
| GET | `/api/internal/dashboard/grafana-embed-config` | Dashboard settings for the logged-in user |

Acquiring a lock takes no body. Heartbeat and release take `{"lockToken": "..."}`. The officer is always the logged-in user.

## Secrets

- Never commit `infra/.env`, `infra/.env.prod`, or real AWS, database, JWT or encryption keys.
- The backend does not start with the `local` or `prod` profile if a required secret is missing.
- The demo migrations contain bcrypt hashes only. Do not use the demo accounts in production.

## Status

The main flow works from report to closure: submission with evidence, urgency scoring, unit queue, claiming, transfers, investigation handoff, closure, live updates and the Grafana dashboard. [APP-OVERVIEW.md](APP-OVERVIEW.md) lists the known limits.
