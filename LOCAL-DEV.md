# Local development secrets

Nothing in this repository should contain real credentials. Use environment variables or a gitignored `.env` file.

## Docker Compose (recommended)

```powershell
# From repo root (Windows)
.\infra\scripts\generate-local-env.ps1

cd infra
docker compose up --build
```

```bash
# Unix
chmod +x infra/scripts/generate-local-env.sh
./infra/scripts/generate-local-env.sh
cd infra && docker compose up --build
```

Or copy `infra/.env.example` to `infra/.env` and fill in values yourself (min 32 chars for `JWT_SECRET`; `ANONYMITY_DEK` = base64-encoded 32-byte AES key).

## Running backend without Docker

Export the same variables before starting Spring Boot with profile `local`:

- `SPRING_DATASOURCE_PASSWORD`
- `JWT_SECRET` (min 32 characters)
- `ANONYMITY_DEK` (base64, 32 bytes decoded)

**Windows (recommended):** load `infra/.env` automatically:

```powershell
cd backend
.\run-local.ps1
```

Or manually:

```powershell
Get-Content ..\infra\.env | ForEach-Object {
  if ($_ -match '^\s*([^#=]+)=(.*)$') { Set-Item -Path "env:$($matches[1].Trim())" -Value $matches[2].Trim() }
}
.\mvnw spring-boot:run
```

Postgres must be listening on `localhost:5432` (start with `cd infra && docker compose up -d postgres redis`).

If you see `Could not resolve placeholder 'ANONYMITY_DEK'`, the env file was not loaded. If you see `Connection to localhost:5432 refused`, start Postgres first.

## Demo database users

Flyway seeds **bcrypt password hashes** for local/demo accounts. Plaintext passwords are **not** stored in git. Integration tests reference a shared test password in test sources only.

**Local password for all demo accounts:** `Password123!`

### Demo roster — TP.HCM (province `12`)

Five police units; all internal accounts use password `Password123!`.

| Unit code | Unit name | Ward | Duty officers (trực ban) | Investigators (điều tra) | Commander |
|-----------|-----------|------|--------------------------|--------------------------|-----------|
| `UNIT-W7948` | CAP Phường Bến Thành | 7948 | `officer.demo`, `officer.demo2` | `investigator.demo`, `investigator.demo2`, `investigator.demo3`, `investigator.demo4` | — |
| `UNIT-W2572` | CAP Phường Bàn Cờ | 2572 | `officer.banco` | `investigator.banco.social`, `investigator.banco.drugs` | — |
| `UNIT-W7692` | CAP Phường Sài Gòn | 7692 | `officer.saigon` | `investigator.saigon.cyber`, `investigator.saigon.economic` | — |
| `UNIT-W524` | CAP Phường Xóm Chiếu | 524 | `officer.ward524` | `investigator.ward524.social` | — |
| `UNIT-P12` | CATP TP.HCM | *(provincial)* | `officer.p12` | `investigator.p12.social`, `investigator.p12.drugs`, `investigator.p12.cyber`, `investigator.p12.economic` | `commander.demo` *(province scope — accepts escalations)* |

#### Every HCM police account

| Username | Role | Unit | Ward | Display name |
|----------|------|------|------|--------------|
| `officer.demo` | Duty officer | `UNIT-W7948` Bến Thành | 7948 | — |
| `officer.demo2` | Duty officer | `UNIT-W7948` Bến Thành | 7948 | — |
| `investigator.demo` | Investigator | `UNIT-W7948` Bến Thành | 7948 | — |
| `investigator.demo2` | Investigator | `UNIT-W7948` Bến Thành | 7948 | — |
| `investigator.demo3` | Investigator | `UNIT-W7948` Bến Thành | 7948 | — |
| `investigator.demo4` | Investigator | `UNIT-W7948` Bến Thành | 7948 | — |
| `officer.banco` | Duty officer | `UNIT-W2572` Bàn Cờ | 2572 | Trần Văn Bàn Cờ |
| `investigator.banco.social` | Investigator | `UNIT-W2572` Bàn Cờ | 2572 | — |
| `investigator.banco.drugs` | Investigator | `UNIT-W2572` Bàn Cờ | 2572 | — |
| `officer.saigon` | Duty officer | `UNIT-W7692` Sài Gòn | 7692 | Lê Thị Sài Gòn |
| `investigator.saigon.cyber` | Investigator | `UNIT-W7692` Sài Gòn | 7692 | — |
| `investigator.saigon.economic` | Investigator | `UNIT-W7692` Sài Gòn | 7692 | — |
| `officer.ward524` | Duty officer | `UNIT-W524` Xóm Chiếu | 524 | — |
| `investigator.ward524.social` | Investigator | `UNIT-W524` Xóm Chiếu | 524 | — |
| `officer.p12` | Duty officer | `UNIT-P12` CATP TP.HCM | — | Phạm Văn CATP |
| `investigator.p12.social` | Investigator | `UNIT-P12` CATP TP.HCM | — | — |
| `investigator.p12.drugs` | Investigator | `UNIT-P12` CATP TP.HCM | — | — |
| `investigator.p12.cyber` | Investigator | `UNIT-P12` CATP TP.HCM | — | — |
| `investigator.p12.economic` | Investigator | `UNIT-P12` CATP TP.HCM | — | — |
| `commander.demo` | Commander | `UNIT-P12` CATP TP.HCM | — | — |

**Headcount:** 20 HCM police (6 duty officers, 13 investigators, 1 commander).

**Other demo accounts**

| Username | Role | Notes |
|----------|------|--------|
| `citizen.demo`, `citizen.demo2`, `citizen.demo3` | Citizen | Report submission only |
| `admin.demo` | Admin | System-wide; not tied to a ward |

Sau khi thêm migration seed mới, reset DB local: `cd infra && docker compose down -v && docker compose up --build`.

### Demo flows (transfer / escalation)

| Flow | Login | Action |
|------|-------|--------|
| Sai phường | `officer.demo` | Điều chỉnh đơn vị phụ trách → phường khác → `officer.ward524` tiếp nhận |
| Chuyển điều tra | `officer.demo` | Chuyển sang điều tra → chọn `UNIT-W7948` (4 ĐTV trực) → auto-gán một trong `investigator.demo`–`demo4` theo tải |
| Chuyển cấp tỉnh (xác minh) | `officer.demo` | Điều chỉnh → CATP TP.HCM → `commander.demo` chấp nhận; sau accept auto-gán `officer.p12` |
| Chuyển cấp tỉnh (điều tra) | `investigator.demo` | Điều chỉnh → CATP TP.HCM → gán `investigator.p12.*` |

**Production:** do not rely on demo seed migrations; provision users separately and rotate all secrets.

## Before pushing to GitHub

- Confirm `infra/.env` is not tracked (`git status`).
- Never commit AWS keys, JWT secrets, DEKs, or production DB passwords.
- If secrets were ever committed, rotate them and rewrite git history before pushing.
