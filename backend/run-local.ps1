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

$infraDir = Join-Path $repoRoot "infra"
$composeFile = Join-Path $infraDir "docker-compose.yml"
$compose = @("compose", "-f", $composeFile, "-p", "crime-report")
Push-Location $infraDir
$postgresUp = docker @compose ps --status running --services 2>$null | Select-String -Pattern "^postgres$"
if (-not $postgresUp) {
    Write-Host "Starting postgres + redis (Docker)..." -ForegroundColor Cyan
    docker @compose up -d postgres redis
    if ($LASTEXITCODE -ne 0) {
        Pop-Location
        exit $LASTEXITCODE
    }
    Write-Host "Waiting for postgres on localhost:5432..." -ForegroundColor DarkGray
    $ready = $false
    for ($i = 0; $i -lt 30; $i++) {
        docker @compose exec -T postgres pg_isready -U app -d report_case_db 2>$null | Out-Null
        if ($LASTEXITCODE -eq 0) { $ready = $true; break }
        Start-Sleep -Seconds 2
    }
    if (-not $ready) {
        Pop-Location
        Write-Host "Postgres did not become ready in time." -ForegroundColor Red
        exit 1
    }
}
Pop-Location

Set-Location $PSScriptRoot
& .\mvnw spring-boot:run @args
