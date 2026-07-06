# Seeds Grafana demo data (historical duty shifts + report cases) into local Postgres.
#
# Usage (from repo root):
#   .\infra\scripts\seed-grafana-demo.ps1
#   .\infra\scripts\seed-grafana-demo.ps1 -AnchorDate "2026-07-02T15:30:00+07:00"
#   .\infra\scripts\seed-grafana-demo.ps1 -NoReset
#   .\infra\scripts\seed-grafana-demo.ps1 -ContainerName crime-report-postgres-1
#
# Requires: Docker, Flyway demo seeds applied (V4/V5), infra/.env

param(
    [string]$AnchorDate = "",
    [switch]$NoReset,
    [string]$ContainerName = ""
)

if ([string]::IsNullOrWhiteSpace($AnchorDate)) {
    $vnTz = [System.TimeZoneInfo]::FindSystemTimeZoneById("SE Asia Standard Time")
    $anchorVn = [System.TimeZoneInfo]::ConvertTime([DateTime]::UtcNow, $vnTz).AddHours(-1)
    $AnchorDate = $anchorVn.ToString("yyyy-MM-dd'T'HH:mm:ss") + "+07:00"
}

$ErrorActionPreference = "Stop"

$repoRoot = Resolve-Path (Join-Path $PSScriptRoot "..\..")
$infraDir = Join-Path $repoRoot "infra"
$envFile = Join-Path $infraDir ".env"
$sqlFile = Join-Path $PSScriptRoot "seed\grafana-demo.sql"

if (-not (Test-Path $envFile)) {
    Write-Host "Missing infra/.env - run: .\infra\scripts\generate-local-env.ps1" -ForegroundColor Yellow
    exit 1
}

if (-not (Test-Path $sqlFile)) {
    Write-Host "Missing seed SQL: $sqlFile" -ForegroundColor Red
    exit 1
}

function Get-EnvValue {
    param([string]$Name)
    foreach ($line in Get-Content $envFile) {
        if ($line -match ('^\s*' + [regex]::Escape($Name) + '=(.*)$')) {
            return $Matches[1].Trim()
        }
    }
    return $null
}

$dbUser = Get-EnvValue -Name "POSTGRES_USER"
if (-not $dbUser) { $dbUser = "app" }
$dbName = Get-EnvValue -Name "POSTGRES_DB"
if (-not $dbName) { $dbName = "report_case_db" }
$dbPassword = Get-EnvValue -Name "POSTGRES_PASSWORD"
if (-not $dbPassword) {
    Write-Host "POSTGRES_PASSWORD not set in infra/.env" -ForegroundColor Red
    exit 1
}

if (-not $ContainerName) {
    $ContainerName = docker ps --format "{{.Names}}" |
        Where-Object { $_ -like "*postgres*" -and $_ -like "*crime-report*" } |
        Select-Object -First 1
    if (-not $ContainerName) {
        Write-Host "Postgres container not found - start stack: cd infra; docker compose up -d postgres" -ForegroundColor Yellow
        exit 1
    }
}

docker exec $ContainerName pg_isready -U $dbUser -d $dbName 2>$null | Out-Null
if ($LASTEXITCODE -ne 0) {
    Write-Host "Postgres not ready in container $ContainerName" -ForegroundColor Red
    exit 1
}

$resetFlag = if ($NoReset) { "false" } else { "true" }
$escapedAnchor = $AnchorDate.Replace("'", "''")

Write-Host "Loading seed functions into $ContainerName ..." -ForegroundColor Cyan
Get-Content $sqlFile -Raw | docker exec -i -e PGPASSWORD=$dbPassword $ContainerName psql -U $dbUser -d $dbName -v ON_ERROR_STOP=1 -q
if ($LASTEXITCODE -ne 0) { exit 1 }

Write-Host "Running seed_grafana_demo(anchor=$AnchorDate, reset=$resetFlag) ..." -ForegroundColor Cyan
$query = "SELECT metric, value FROM seed_grafana_demo(TIMESTAMPTZ '$escapedAnchor', $resetFlag);"
docker exec -e PGPASSWORD=$dbPassword $ContainerName psql -U $dbUser -d $dbName -v ON_ERROR_STOP=1 -c $query
if ($LASTEXITCODE -ne 0) { exit 1 }

Write-Host "Grafana demo seed complete." -ForegroundColor Green
Write-Host "Filter cases in Grafana: case_code LIKE 'GRF-%'"
