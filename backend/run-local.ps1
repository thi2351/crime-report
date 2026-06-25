# Load infra/.env and start Spring Boot (profile local).
# Requires Postgres (+ Redis for jobs) — e.g. `cd infra; docker compose up -d postgres redis`
$ErrorActionPreference = "Stop"

$repoRoot = Split-Path -Parent $PSScriptRoot
$envFile = Join-Path $repoRoot "infra\.env"

if (-not (Test-Path $envFile)) {
    Write-Host "Missing infra/.env — run from repo root:" -ForegroundColor Red
    Write-Host "  .\infra\scripts\generate-local-env.ps1" -ForegroundColor Yellow
    exit 1
}

Get-Content $envFile | ForEach-Object {
    if ($_ -match '^\s*([^#=]+)=(.*)$') {
        Set-Item -Path "env:$($matches[1].Trim())" -Value $matches[2].Trim()
    }
}

Write-Host "Loaded secrets from infra/.env" -ForegroundColor Green
Write-Host "Ensure Postgres is up (localhost:5432) — e.g. cd infra && docker compose up -d postgres redis" -ForegroundColor Cyan

Set-Location $PSScriptRoot
& .\mvnw spring-boot:run @args
