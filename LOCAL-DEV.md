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

**Production:** do not rely on demo seed migrations; provision users separately and rotate all secrets.

## Before pushing to GitHub

- Confirm `infra/.env` is not tracked (`git status`).
- Never commit AWS keys, JWT secrets, DEKs, or production DB passwords.
- If secrets were ever committed, rotate them and rewrite git history before pushing.
