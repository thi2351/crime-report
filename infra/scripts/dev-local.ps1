# Local dev: Docker = postgres + redis only; backend + worker + frontend on host.
# Evidence: APP_EVIDENCE_STORAGE_* from infra/.env (AWS S3 or local disk).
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

$composeFile = Join-Path $infraDir "docker-compose.yml"
$composeArgs = @("-f", $composeFile, "-p", "crime-report")

function Get-DockerPortOwner([int]$Port) {
    $lines = docker ps --format "{{.Names}} {{.Ports}}" 2>$null
    if (-not $lines) { return $null }
    foreach ($line in $lines) {
        if ($line -match ":$Port->") {
            return ($line -split ' ')[0]
        }
    }
    return $null
}

function Test-PostgresReady([string]$ContainerName) {
    if (-not $ContainerName) { return $false }
    docker exec $ContainerName pg_isready -U app -d report_case_db 2>$null | Out-Null
    return $LASTEXITCODE -eq 0
}

function Test-TcpOpen([string]$HostName, [int]$Port) {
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

$pgOwner = Get-DockerPortOwner 5432
$redisOwner = Get-DockerPortOwner 6379
$postgresReady = Test-PostgresReady $pgOwner
$redisReady = Test-TcpOpen "127.0.0.1" 6379

if ($postgresReady -and $redisReady) {
    Write-Host "Using existing Docker infra on localhost:" -ForegroundColor Green
    Write-Host "  Postgres :5432 ($pgOwner)" -ForegroundColor DarkGray
    Write-Host "  Redis    :6379 ($redisOwner)" -ForegroundColor DarkGray
} else {
    if ($pgOwner -or $redisOwner) {
        Write-Host "Ports 5432/6379 are taken but not healthy. Clean up, then re-run:" -ForegroundColor Red
        if ($pgOwner) { Write-Host "  docker rm -f $pgOwner" -ForegroundColor Yellow }
        if ($redisOwner) { Write-Host "  docker rm -f $redisOwner" -ForegroundColor Yellow }
        docker rm -f crime-report-postgres-1 crime-report-redis-1 2>$null | Out-Null
        exit 1
    }

    Write-Host "Starting postgres + redis (Docker, project crime-report)..." -ForegroundColor Cyan
    Push-Location $infraDir
    docker compose @composeArgs up -d postgres redis
    if ($LASTEXITCODE -ne 0) {
        Pop-Location
        exit $LASTEXITCODE
    }
    Pop-Location
    $pgOwner = Get-DockerPortOwner 5432
    $postgresReady = $false
}

if (-not $postgresReady) {
    Write-Host "Waiting for postgres on localhost:5432..." -ForegroundColor DarkGray
    for ($i = 0; $i -lt 30; $i++) {
        if (Test-PostgresReady $pgOwner) { $postgresReady = $true; break }
        Start-Sleep -Seconds 2
        if (-not $pgOwner) { $pgOwner = Get-DockerPortOwner 5432 }
    }
}
if (-not $postgresReady) {
    Write-Host "Postgres did not become ready in time." -ForegroundColor Red
    exit 1
}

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

Import-DotEnv $envFile

$storagePath = ($evidenceDir -replace "\\", "/")
$evidenceMode = if ($env:APP_EVIDENCE_STORAGE_MODE) { $env:APP_EVIDENCE_STORAGE_MODE.Trim() } else { "local" }
if ($evidenceMode -eq "s3") {
    if (-not $env:APP_EVIDENCE_STORAGE_S3_BUCKET -or -not $env:APP_EVIDENCE_STORAGE_S3_REGION) {
        Write-Host "S3 mode requires APP_EVIDENCE_STORAGE_S3_BUCKET and APP_EVIDENCE_STORAGE_S3_REGION in infra/.env" -ForegroundColor Red
        exit 1
    }
    $evidenceHint = "AWS S3 s3://$($env:APP_EVIDENCE_STORAGE_S3_BUCKET) ($($env:APP_EVIDENCE_STORAGE_S3_REGION))"
} else {
    if (-not $env:APP_EVIDENCE_STORAGE_LOCAL_BASE_PATH) {
        $env:APP_EVIDENCE_STORAGE_LOCAL_BASE_PATH = $storagePath
    }
    $evidenceHint = "local → $storagePath"
}

function Escape-ForSingleQuoted([string]$s) {
    return $s.Replace("'", "''")
}

$dbPass = Escape-ForSingleQuoted $env:SPRING_DATASOURCE_PASSWORD
$jwt = Escape-ForSingleQuoted $env:JWT_SECRET
$dek = Escape-ForSingleQuoted $env:ANONYMITY_DEK
$envFileForChild = ($envFile -replace "\\", "/")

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

$backendCmd = @"
Set-Location '$backendDir'
$loadEnvBlock
`$env:SPRING_DATASOURCE_URL = 'jdbc:postgresql://localhost:5432/report_case_db'
`$env:SPRING_DATASOURCE_USERNAME = 'app'
`$env:SPRING_DATASOURCE_PASSWORD = '$dbPass'
`$env:SPRING_DATA_REDIS_HOST = 'localhost'
`$env:JWT_SECRET = '$jwt'
`$env:ANONYMITY_DEK = '$dek'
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
Write-Host 'Worker → DISPATCH_CASE jobs (Redis queue, no HTTP port)' -ForegroundColor Green
.\mvnw spring-boot:run '-Dspring-boot.run.profiles=local,worker'
"@

$frontendCmd = @"
Set-Location '$frontendDir'
Write-Host 'Frontend → http://localhost:3000' -ForegroundColor Green
npm run dev
"@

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

Write-Host ""
Write-Host "Opening backend and worker in new terminals..." -ForegroundColor Cyan

if (Test-TcpPort "127.0.0.1" 8080) {
    Write-Host "Port 8080 already in use — stop docker backend first:" -ForegroundColor Red
    Write-Host "  cd infra; docker compose stop backend-api worker frontend" -ForegroundColor Yellow
    exit 1
}

Start-Process pwsh -ArgumentList "-NoExit", "-Command", $backendCmd
Start-Sleep -Seconds 2
Start-Process pwsh -ArgumentList "-NoExit", "-Command", $workerCmd

Write-Host "Waiting for backend on 127.0.0.1:8080 (first boot ~20-40s)..." -ForegroundColor DarkGray
$backendReady = $false
for ($i = 0; $i -lt 60; $i++) {
    if (Test-TcpPort "127.0.0.1" 8080) {
        $backendReady = $true
        break
    }
    Start-Sleep -Seconds 2
}
if (-not $backendReady) {
    Write-Host "Backend not listening yet — opening frontend anyway; refresh UI once API is up." -ForegroundColor Yellow
}

Start-Process pwsh -ArgumentList "-NoExit", "-Command", $frontendCmd

Write-Host ""
Write-Host "=== dev-local.ps1 opened 3 terminals ===" -ForegroundColor Cyan
Write-Host "  1) Backend  (wait for Started CrimeReportApplication)" -ForegroundColor White
Write-Host "  2) Worker   (auto-gán cán bộ sau khi dân báo cáo)" -ForegroundColor White
Write-Host "  3) Frontend http://localhost:3000" -ForegroundColor White
Write-Host ""
Write-Host "Infra:   postgres :5432, redis :6379 (Docker, -p crime-report)" -ForegroundColor Green
Write-Host "API:     http://localhost:8080  (~20s first boot)" -ForegroundColor Green
Write-Host "Worker:  auto-dispatch after citizen submit (profile local,worker)" -ForegroundColor Green
Write-Host "UI:      http://localhost:3000" -ForegroundColor Green
Write-Host "Evidence: $evidenceHint" -ForegroundColor Green
Write-Host ""
Write-Host "Stop infra: cd infra; docker compose -p crime-report down" -ForegroundColor DarkGray
