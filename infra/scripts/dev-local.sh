#!/usr/bin/env bash
# Local dev: Docker = postgres + redis only; backend + worker + frontend on host.
# Evidence uploads land in repo storage/evidence/
#
# Usage (from repo root):
#   chmod +x infra/scripts/dev-local.sh
#   ./infra/scripts/dev-local.sh

set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
INFRA="$ROOT/infra"
ENV_FILE="$INFRA/.env"
EVIDENCE_DIR="$ROOT/storage/evidence"
BACKEND="$ROOT/backend"
FRONTEND="$ROOT/frontend"

if [[ ! -f "$ENV_FILE" ]]; then
  echo "Missing infra/.env — run: ./infra/scripts/generate-local-env.sh"
  exit 1
fi

mkdir -p "$EVIDENCE_DIR"

set -a
# shellcheck disable=SC1090
source "$ENV_FILE"
set +a

echo "Starting postgres + redis (Docker)..."
(cd "$INFRA" && docker compose up -d postgres redis)

echo "Waiting for postgres..."
for _ in $(seq 1 30); do
  if (cd "$INFRA" && docker compose exec -T postgres pg_isready -U app -d report_case_db >/dev/null 2>&1); then
    break
  fi
  sleep 2
done

export SPRING_DATASOURCE_URL="jdbc:postgresql://localhost:5432/report_case_db"
export SPRING_DATASOURCE_USERNAME="app"
export SPRING_DATA_REDIS_HOST="localhost"
if [[ "${APP_EVIDENCE_STORAGE_MODE:-local}" != "s3" ]]; then
  export APP_EVIDENCE_STORAGE_LOCAL_BASE_PATH="$EVIDENCE_DIR"
fi

echo ""
echo "Starting backend (background)..."
(cd "$BACKEND" && ./mvnw spring-boot:run -Dspring-boot.run.profiles=local) &
BACKEND_PID=$!

echo "Starting worker (background, DISPATCH_CASE jobs)..."
(cd "$BACKEND" && ./mvnw spring-boot:run -Dspring-boot.run.profiles=local,worker) &
WORKER_PID=$!

echo "Starting frontend (background)..."
(cd "$FRONTEND" && npm run dev) &
FRONTEND_PID=$!

echo ""
echo "Infra:   postgres :5432, redis :6379 (Docker)"
echo "API:     http://localhost:8080"
echo "Worker:  auto-dispatch after citizen submit (profile local,worker)"
echo "UI:      http://localhost:3000"
if [[ "${APP_EVIDENCE_STORAGE_MODE:-local}" == "s3" ]]; then
  echo "Evidence: S3 ${APP_EVIDENCE_STORAGE_S3_BUCKET} (${APP_EVIDENCE_STORAGE_S3_REGION})"
else
  echo "Files:  $EVIDENCE_DIR"
fi
echo ""
echo "Press Ctrl+C to stop backend/worker/frontend; then: cd infra && docker compose down"
trap 'kill $BACKEND_PID $WORKER_PID $FRONTEND_PID 2>/dev/null || true' INT TERM
wait
