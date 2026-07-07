#!/usr/bin/env bash
# Seeds Grafana demo data (historical duty shifts + report cases) into local Postgres.
#
# Usage (from repo root):
#   ./infra/scripts/seed-grafana-demo.sh
#   ./infra/scripts/seed-grafana-demo.sh --anchor-date "2026-07-02T15:30:00+07:00"
#   ./infra/scripts/seed-grafana-demo.sh --no-reset
#   ./infra/scripts/seed-grafana-demo.sh --container crime-report-postgres-1
#
# Requires: Docker, Flyway demo seeds applied (V4/V5), infra/.env

set -euo pipefail

ANCHOR_DATE=""
RESET="true"
CONTAINER=""

while [[ $# -gt 0 ]]; do
  case "$1" in
    --anchor-date)
      ANCHOR_DATE="$2"
      shift 2
      ;;
    --no-reset)
      RESET="false"
      shift
      ;;
    --container)
      CONTAINER="$2"
      shift 2
      ;;
    -h|--help)
      sed -n '2,10p' "$0"
      exit 0
      ;;
    *)
      echo "Unknown option: $1" >&2
      exit 1
      ;;
  esac
done

if [[ -z "$ANCHOR_DATE" ]]; then
  ANCHOR_DATE="$(TZ=Asia/Ho_Chi_Minh date --date='1 hour ago' +%Y-%m-%dT%H:%M:%S+07:00)"
fi

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
REPO_ROOT="$(cd "$SCRIPT_DIR/../.." && pwd)"
INFRA_DIR="$REPO_ROOT/infra"
ENV_FILE="$INFRA_DIR/.env"
SQL_FILE="$SCRIPT_DIR/seed/grafana-demo.sql"

if [[ ! -f "$ENV_FILE" ]]; then
  echo "Missing infra/.env — run: ./infra/scripts/generate-local-env.sh" >&2
  exit 1
fi

if [[ ! -f "$SQL_FILE" ]]; then
  echo "Missing seed SQL: $SQL_FILE" >&2
  exit 1
fi

# shellcheck disable=SC1090
set -a
source "$ENV_FILE"
set +a

DB_USER="${POSTGRES_USER:-app}"
DB_NAME="${POSTGRES_DB:-report_case_db}"

if [[ -z "${POSTGRES_PASSWORD:-}" ]]; then
  echo "POSTGRES_PASSWORD not set in infra/.env" >&2
  exit 1
fi

if [[ -z "$CONTAINER" ]]; then
  CONTAINER="$(docker ps --format '{{.Names}}' | grep -E 'crime-report.*postgres|postgres.*crime-report' | head -n 1 || true)"
  if [[ -z "$CONTAINER" ]]; then
    echo "Postgres container not found — start stack: cd infra && docker compose up -d postgres" >&2
    exit 1
  fi
fi

docker exec "$CONTAINER" pg_isready -U "$DB_USER" -d "$DB_NAME" >/dev/null

echo "Loading seed functions into $CONTAINER ..."
docker exec -i -e PGPASSWORD="$POSTGRES_PASSWORD" "$CONTAINER" \
  psql -U "$DB_USER" -d "$DB_NAME" -v ON_ERROR_STOP=1 -q < "$SQL_FILE"

ESCAPED_ANCHOR="${ANCHOR_DATE//\'/''}"
echo "Running seed_grafana_demo(anchor=$ANCHOR_DATE, reset=$RESET) ..."
docker exec -e PGPASSWORD="$POSTGRES_PASSWORD" "$CONTAINER" \
  psql -U "$DB_USER" -d "$DB_NAME" -v ON_ERROR_STOP=1 \
  -c "SELECT metric, value FROM seed_grafana_demo(TIMESTAMPTZ '$ESCAPED_ANCHOR', $RESET);"

echo "Grafana demo seed complete."
echo "Filter cases in Grafana: case_code LIKE 'GRF-%'"
