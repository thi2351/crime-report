# Module layout (team convention)

Each feature module under `com.crime_report.modules.{name}/`:

```text
{module}/
├── controller/              # HTTP endpoints only (@RestController)
├── webmodels/               # Request / Response DTOs for JSON (frontend contract)
├── docentities/             # JPA entities mapping PostgreSQL tables
│   └── repository/          # Spring Data JpaRepository, native SQL repos
├── domain/                  # Enums, mappers, domain rules (no HTTP, no JPA table)
├── business/
│   ├── command/             # Write side: *Command, *Handler
│   └── query/               # Read side: *QueryHandler
├── job/                     # Background workers (@Profile worker) — optional
└── service/                 # Module infra (EvidenceStorageService, upload orchestrator) — optional
```

## Data flow

```text
Frontend JSON
    → controller
    → webmodels (Request)
    → business.command | business.query
    → docentities (+ repository)
    → PostgreSQL

Response: entity/domain → webmodels (Response) → controller → JSON
```

## Examples

| Layer | reportcase | evidence |
|---|---|---|
| service | — | `EvidenceStorageService` (local / S3), upload orchestrator |
| controller | `ReportCaseController` | `EvidenceController` |
| webmodels | `SubmitReportCaseRequest` | — |
| docentities | `CrimeCategoryEntity` | — |
| domain | `InternalCaseStatus` | `EvidenceUploadStatus` |
| business.command | `SubmitReportCaseHandler` | `ConfirmEvidenceUploadHandler` |
| business.query | `GetCrimeCategoriesQueryHandler` | — |

## Notes

- Package names are lowercase: `webmodels`, `docentities` (Java convention).
- Do not return `docentities` from controller — map to `webmodels` first.
- `domain/` is not `docentities`: no direct DB mapping (status enums, scoring rules).
