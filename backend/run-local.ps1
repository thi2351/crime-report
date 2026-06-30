# Load infra/.env and start Spring Boot (profile local).
# Evidence storage: reads APP_EVIDENCE_STORAGE_* from infra/.env (S3 or local).
#
# Requires Postgres + Redis — e.g. `cd infra; docker compose up -d postgres redis`
# Dispatch routes to unit queue in-process after submit; worker JVM is optional for DISPATCH_CASE
# Worker profile is optional for local API-only runs.
# Run frontend separately: `cd frontend; npm run dev` (Vite proxies /api → :8080)
$ErrorActionPreference = "Stop"

$repoRoot = Split-Path -Parent $PSScriptRoot
$envFile = Join-Path $repoRoot "infra\.env"
$evidenceDir = Join-Path $repoRoot "storage\evidence"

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

$evidenceMode = if ($env:APP_EVIDENCE_STORAGE_MODE) { $env:APP_EVIDENCE_STORAGE_MODE.Trim() } else { "local" }

if ($evidenceMode -eq "s3") {
    if (-not $env:APP_EVIDENCE_STORAGE_S3_BUCKET -or -not $env:APP_EVIDENCE_STORAGE_S3_REGION) {
        Write-Host "S3 mode requires in infra/.env:" -ForegroundColor Red
        Write-Host "  APP_EVIDENCE_STORAGE_MODE=s3" -ForegroundColor Yellow
        Write-Host "  APP_EVIDENCE_STORAGE_S3_BUCKET=..." -ForegroundColor Yellow
        Write-Host "  APP_EVIDENCE_STORAGE_S3_REGION=..." -ForegroundColor Yellow
        Write-Host "  AWS_ACCESS_KEY_ID / AWS_SECRET_ACCESS_KEY (or AWS_PROFILE)" -ForegroundColor Yellow
        exit 1
    }
    $evidenceHint = "AWS S3 s3://$($env:APP_EVIDENCE_STORAGE_S3_BUCKET) ($($env:APP_EVIDENCE_STORAGE_S3_REGION))"
} else {
    New-Item -ItemType Directory -Force -Path $evidenceDir | Out-Null
    if (-not $env:APP_EVIDENCE_STORAGE_LOCAL_BASE_PATH) {
        $env:APP_EVIDENCE_STORAGE_LOCAL_BASE_PATH = ($evidenceDir -replace "\\", "/")
    }
    $evidenceHint = "local → $($env:APP_EVIDENCE_STORAGE_LOCAL_BASE_PATH)"
}

Write-Host "Loaded secrets from infra/.env" -ForegroundColor Green
Write-Host "Evidence storage: $evidenceHint" -ForegroundColor Green
if ($evidenceMode -eq "s3") {
    Write-Host "S3 browser upload needs bucket CORS for http://localhost:3000 + PUT — see infra/s3/bucket-cors-localhost.json" -ForegroundColor DarkGray
}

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

function Test-TcpPort([string]$HostName, [int]$Port) {
    $client = New-Object System.Net.Sockets.TcpClient
    try {
        $client.Connect($HostName, $Port)
        return $true
    } catch {
        return $false
    } finally {
        $client.Dispose()
    }
}

if (Test-TcpPort "127.0.0.1" 8080) {
    Write-Host ""
    Write-Host "Port 8080 is already in use." -ForegroundColor Red
    Write-Host "  cd infra; docker compose stop backend-api worker frontend" -ForegroundColor Yellow
    exit 1
}

Set-Location $PSScriptRoot
& .\mvnw spring-boot:run @args
