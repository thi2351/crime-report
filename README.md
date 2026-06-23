# Crime Report — MVP Public Report Case System

Monorepo template based on [mvp-public-report-case-architecture.md](mvp-public-report-case-architecture.md).

**How to implement:** [docs/IMPLEMENTATION-GUIDE.md](docs/IMPLEMENTATION-GUIDE.md)  
**Report Case module (start here):** [docs/GUIDE-REPORT-CASE.md](docs/GUIDE-REPORT-CASE.md)  
**Technical deep dive:** [docs/TECHNICAL-DEEP-DIVE.md](docs/TECHNICAL-DEEP-DIVE.md)

## Stack

| Layer | Tech |
|---|---|
| Backend | Spring Boot modular monolith + CQRS |
| DB | PostgreSQL + PostGIS |
| Files | Local filesystem (dev) or AWS S3 (production) |
| Locks & jobs | Redis |
| Frontend | React + TypeScript (Vite) |

## Structure

```text
crime-report/
├── backend/                 # API + worker (same JAR, profile worker)
├── frontend/
├── infra/                   # docker-compose (postgres, redis, api, worker)
├── docs/
└── mvp-public-report-case-architecture.md
```

## Backend modules

| Module | Responsibility |
|---|---|
| `reportcase` | Case lifecycle, status machine, public status mapping |
| `evidence` | Evidence upload URLs (local or S3), confirm-upload, reconciliation |
| `anonymity` | Encrypt reporter identity |
| `urgencyscoring` | Internal preliminary score (not public) |
| `dispatch` | PostGIS nearest-unit routing |
| `caselocking` | Redis TTL lock + heartbeat + explicit unlock |
| `dashboard` | Summary & heatmap queries |

Each CQRS module: `command/`, `query/`, `model/`, `persistence/`, `web/`, `job/` (where applicable).

## Quick start

**Secrets are not in git.** Generate a local `.env` first — see [LOCAL-DEV.md](LOCAL-DEV.md).

```powershell
# Windows — from repo root
.\infra\scripts\generate-local-env.ps1
.\infra\scripts\dev-up.ps1 -Build   # first time; later use dev-up.ps1 without -Build
```

```bash
# Unix
./infra/scripts/generate-local-env.sh
./infra/scripts/dev-up.sh --build
```

See [LOCAL-DEV.md](LOCAL-DEV.md) for faster daily workflow (Vite on host, skip Docker rebuild).

- API: http://localhost:8080  
- Frontend: http://localhost:3000  

Evidence files default to **local filesystem** storage in dev. No MinIO container is required for local dev.

### Security before GitHub push

- Never commit `infra/.env`, `.env.prod`, or real AWS/DB/JWT/DEK values.
- Config uses `${JWT_SECRET}`, `${ANONYMITY_DEK}`, etc. — app fails startup if missing (local/prod).
- Demo SQL seeds contain **bcrypt hashes only** (no plaintext passwords in migrations).

### Backend Docker images

Two images, same JAR, different baked defaults:

| Image | Dockerfile | Storage | Spring profile |
|---|---|---|---|
| Dev | `backend/Dockerfile.dev` | local filesystem (`/data/evidence` volume) | `local` |
| Prod | `backend/Dockerfile.prod` | AWS S3 | `prod` |

**Dev** (docker-compose):

```bash
cd infra
docker compose up --build
# builds crime-report-backend:dev from Dockerfile.dev
```

**Prod** (example — adapt for ECS/k8s):

```bash
docker build -f backend/Dockerfile.prod -t crime-report-backend:prod backend/
# or see infra/docker-compose.prod.example.yml + infra/.env.prod.example
```

`backend/Dockerfile` is an alias of the dev image for backward compatibility.

### Evidence storage config

Dev image defaults are baked in; override via env if needed:

- `APP_EVIDENCE_STORAGE_LOCAL_BASE_PATH` — default `/data/evidence` in Docker
- `APP_EVIDENCE_STORAGE_LOCAL_PUBLIC_BASE_URL` — default `http://localhost:8080`

Prod image requires runtime env (see `application-prod.yml` and `infra/.env.prod.example`):

- `APP_EVIDENCE_STORAGE_S3_REGION`, `APP_EVIDENCE_STORAGE_S3_BUCKET`
- `JWT_SECRET`, `ANONYMITY_DEK`
- AWS credentials via IAM role or `AWS_ACCESS_KEY_ID` / `AWS_SECRET_ACCESS_KEY`
- Optional: `APP_EVIDENCE_STORAGE_S3_ENDPOINT_OVERRIDE` for S3-compatible endpoints

## Key API routes (skeleton)

| Method | Path |
|---|---|
| POST | `/api/report-cases` |
| POST | `/api/evidences/{id}/confirm-upload` |
| POST | `/api/report-cases/{id}/lock` |
| DELETE | `/api/report-cases/{id}/lock` |
| PATCH | `/api/report-cases/{id}/status` |
| GET | `/api/dashboard/cases-summary` |

## Status

**Template / frame only** — DB schema and module boundaries are in place; business logic marked TODO.
