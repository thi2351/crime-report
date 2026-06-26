# Local dev: Docker = postgres + redis only; backend + worker + frontend on host.
# Evidence uploads land in repo storage/evidence/ (visible in Explorer).
#
# Usage (from repo root):
#   .\infra\scripts\dev-local.ps1
#
# Requires: Docker, JDK 17+, Node.js, infra/.env (run generate-local-env.ps1 first)

$ErrorActionPreference = "Stop"

$repoRoot = Resolve-Path (Join-Path $PSScriptRoot "..\..")
$infraDir = Join-Path $repoRoot "infra"
$envFile = Join-Path $infraDir ".env"
$evidenceDir = Join-Path $repoRoot "storage\evidence"
$backendDir = Join-Path $repoRoot "backend"
$frontendDir = Join-Path $repoRoot "frontend"

if (-not (Test-Path $envFile)) {
    Write-Host "Missing infra/.env — run: .\infra\scripts\generate-local-env.ps1" -ForegroundColor Yellow
    exit 1
}

New-Item -ItemType Directory -Force -Path $evidenceDir | Out-Null

function Import-DotEnv([string]$path) {
    Get-Content $path | ForEach-Object {
        $line = $_.Trim()
        if ($line -eq "" -or $line.StartsWith("#")) { return }
        $eq = $line.IndexOf("=")
        if ($eq -lt 1) { return }
        $key = $line.Substring(0, $eq).Trim()
        $val = $line.Substring($eq + 1).Trim()
        Set-Item -Path "Env:$key" -Value $val
    }
}

Write-Host "Starting postgres + redis (Docker)..." -ForegroundColor Cyan
Push-Location $infraDir
docker compose up -d postgres redis
if ($LASTEXITCODE -ne 0) {
    Pop-Location
    exit $LASTEXITCODE
}

Write-Host "Waiting for postgres..." -ForegroundColor DarkGray
$ready = $false
for ($i = 0; $i -lt 30; $i++) {
    docker compose exec -T postgres pg_isready -U app -d report_case_db 2>$null | Out-Null
    if ($LASTEXITCODE -eq 0) { $ready = $true; break }
    Start-Sleep -Seconds 2
}
Pop-Location
if (-not $ready) {
    Write-Host "Postgres did not become ready in time." -ForegroundColor Red
    exit 1
}

Import-DotEnv $envFile

function Escape-ForSingleQuoted([string]$s) {
    return $s.Replace("'", "''")
}

$dbPass = Escape-ForSingleQuoted $env:SPRING_DATASOURCE_PASSWORD
$jwt = Escape-ForSingleQuoted $env:JWT_SECRET
$dek = Escape-ForSingleQuoted $env:ANONYMITY_DEK
$storagePath = ($evidenceDir -replace "\\", "/")
$envFileForChild = ($envFile -replace "\\", "/")
$evidenceMode = $env:APP_EVIDENCE_STORAGE_MODE
if ([string]::IsNullOrWhiteSpace($evidenceMode)) { $evidenceMode = "local" }

if ($evidenceMode -eq "s3") {
    $evidenceHint = "S3 bucket $($env:APP_EVIDENCE_STORAGE_S3_BUCKET) ($($env:APP_EVIDENCE_STORAGE_S3_REGION))"
} else {
    $evidenceHint = $storagePath
}

$loadEnvBlock = @"
function Import-DotEnv([string]`$path) {
    Get-Content `$path | ForEach-Object {
        `$line = `$_.Trim()
        if (`$line -eq '' -or `$line.StartsWith('#')) { return }
        `$eq = `$line.IndexOf('=')
        if (`$eq -lt 1) { return }
        `$key = `$line.Substring(0, `$eq).Trim()
        `$val = `$line.Substring(`$eq + 1).Trim()
        Set-Item -Path "Env:`$key" -Value `$val
    }
}
Import-DotEnv '$envFileForChild'
"@

$localEvidenceLine = if ($evidenceMode -ne "s3") {
    "`$env:APP_EVIDENCE_STORAGE_LOCAL_BASE_PATH = '$storagePath'"
} else {
    ""
}

$backendCmd = @"
Set-Location '$backendDir'
$loadEnvBlock
`$env:SPRING_DATASOURCE_URL = 'jdbc:postgresql://localhost:5432/report_case_db'
`$env:SPRING_DATASOURCE_USERNAME = 'app'
`$env:SPRING_DATASOURCE_PASSWORD = '$dbPass'
`$env:SPRING_DATA_REDIS_HOST = 'localhost'
`$env:JWT_SECRET = '$jwt'
`$env:ANONYMITY_DEK = '$dek'
$localEvidenceLine
Write-Host 'Backend → http://localhost:8080' -ForegroundColor Green
Write-Host 'Evidence → $evidenceHint' -ForegroundColor Green
.\mvnw spring-boot:run '-Dspring-boot.run.profiles=local'
"@

$workerCmd = @"
Set-Location '$backendDir'
$loadEnvBlock
`$env:SPRING_DATASOURCE_URL = 'jdbc:postgresql://localhost:5432/report_case_db'
`$env:SPRING_DATASOURCE_USERNAME = 'app'
`$env:SPRING_DATASOURCE_PASSWORD = '$dbPass'
`$env:SPRING_DATA_REDIS_HOST = 'localhost'
`$env:JWT_SECRET = '$jwt'
`$env:ANONYMITY_DEK = '$dek'
$localEvidenceLine
Write-Host 'Worker → DISPATCH_CASE jobs (Redis queue, no HTTP port)' -ForegroundColor Green
.\mvnw spring-boot:run '-Dspring-boot.run.profiles=local,worker'
"@

$frontendCmd = @"
Set-Location '$frontendDir'
Write-Host 'Frontend → http://localhost:3000' -ForegroundColor Green
npm run dev
"@

Write-Host ""
Write-Host "Opening backend, worker, and frontend in new terminals..." -ForegroundColor Cyan
Start-Process pwsh -ArgumentList "-NoExit", "-Command", $backendCmd
Start-Sleep -Seconds 2
Start-Process pwsh -ArgumentList "-NoExit", "-Command", $workerCmd
Start-Sleep -Seconds 1
Start-Process pwsh -ArgumentList "-NoExit", "-Command", $frontendCmd

Write-Host ""
Write-Host "Infra:   postgres :5432, redis :6379 (Docker)" -ForegroundColor Green
Write-Host "API:     http://localhost:8080  (~20s first boot)" -ForegroundColor Green
Write-Host "Worker:  auto-dispatch after citizen submit (profile local,worker)" -ForegroundColor Green
Write-Host "UI:      http://localhost:3000" -ForegroundColor Green
Write-Host "Evidence: $evidenceHint" -ForegroundColor Green
Write-Host ""
Write-Host "Stop infra: cd infra; docker compose down" -ForegroundColor DarkGray
