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
└── service/                 # Module infra (EvidenceStorageService, upload orchestrator) — optional
```

## Data flow

```text
Frontend JSON
    → controller (@PreAuthorize, @Valid)
    → webmodels (Request)
    → business.command | business.query (domain validation + logic)
    → docentities (+ repository)
    → PostgreSQL

Response: entity/domain → webmodels (Response) → controller → JSON
```

## Case events and live updates

```text
handler → case_events (same transaction as the case change)
    → CaseEventOutboxRelay        (polls every second)
    → LiveNotificationBroadcaster (visibility and jurisdiction rules)
    → LiveNotificationRegistry    → SSE → browser refetches through the API
```

- Record case activity through `CaseActivityRecorder`. The relay then sends it to browsers, so handlers never push events themselves.
- Connections are held in memory, so this works with one backend instance. Several instances would need a shared channel, such as Redis pub/sub.
- `SchedulingConfig` enables the relay and is off in the `test` profile.

## Controller responsibilities (HTTP boundary)

| Concern | Where | Example |
|---|---|---|
| Permission | `@PreAuthorize` on controller method | `report_case:reroute`, `report_case:read` |
| Request shape | `@Valid` on `@RequestBody` DTO | `InitiateCaseRoutingRequest` |
| Mapping | webmodels → Command/Query | `new InitiateCaseRoutingRequestCommand(...)` |

Handlers and query handlers called from a guarded controller **do not** repeat `@PreAuthorize`.

Reference: `InternalCaseRoutingController` (story 10.12).

Older controllers (e.g. `InternalReportCaseController`) may still enforce permissions on handlers — migrate when touching those endpoints.

## Validation (two layers)

```text
HTTP JSON
  → controller + @Valid on Request DTO     (shape: null, blank, format, ranges)
  → handler
      → private validate*() using ValidationErrors   (domain: case state, DB rules)
      → policy / repository                          (fail-fast after validation passes)
```

| Layer | Where | Tool | Error response |
|---|---|---|---|
| **Request shape** | `webmodels/*Request` + `@Valid` on controller | Jakarta Bean Validation | `MethodArgumentNotValidException` → `errors[]` (all fields) |
| **Domain rules** | private method on handler, or `{module}/service/*Validator` when reused | `shared.validation.ValidationErrors` | `ValidatorException` → `errors[]` via `Errors.badRequest` |

### `ValidationErrors` (domain layer)

```java
ValidationErrors.create()
    .addIf(caseRow.assignedUnitId() == null, RoutingErrors.ROUTING_SOURCE_UNIT_REQUIRED)
    .addIf(hasPendingRouting(caseRow, caseId), RoutingErrors.ROUTING_REQUEST_PENDING)
    .throwIfAny();
```

- Use `addIf` for independent checks.
- Throw once with every collected `ErrorItem`.
- Keep validation in a **private method on the handler** when it is small and used once; extract a `{module}/service/*Validator` when shared or non-trivial.
- Do **not** use for auth gates (`CaseAccessPolicy`, `requireTargetUnit`) or sequential steps that depend on prior success.

### Authorization vs access policy

| Kind | Layer | Example |
|---|---|---|
| **Permission** (has JWT authority?) | Controller `@PreAuthorize` | `report_case:reroute` |
| **Access** (may this user act on this case/request?) | Handler via `CaseAccessPolicy` / `CaseRoutingPolicy` | assigned officer, target unit |

### Examples (case routing, story 10.12)

| Endpoint | Controller | Handler |
|---|---|---|
| POST `.../routing-requests` | `@Valid` + `report_case:reroute` | `validateForInitiate` |
| GET `.../routing-target-units` | `report_case:read` | `validateCanListTargets` |
| GET `/routing-requests` | `report_case:read` | inbox query only |
| POST `.../accept` / `.../reject` | `report_case:reroute` | `requireTargetUnit` (fail-fast) |

| Endpoint | DTO `@Valid` | Domain validation |
|---|---|---|
| POST routing-request | `InitiateCaseRoutingRequest` | `InitiateCaseRoutingRequestHandler.validateForInitiate` |
| GET routing targets | — | `GetRoutingTargetUnitsQueryHandler.validateCanListTargets` |
| GET internal cases | query params (legacy) | `InternalReportCaseListFilterValidator` |

## Examples

| Layer | reportcase | evidence |
|---|---|---|
| service | `CaseRoutingPolicy` | `EvidenceStorageService` (local / S3), upload orchestrator |
| controller | `InternalCaseRoutingController` | `EvidenceController` |
| webmodels | `InitiateCaseRoutingRequest` | — |
| docentities | `CrimeCategoryEntity` | — |
| domain | `InternalCaseStatus` | `EvidenceUploadStatus` |
| business.command | `InitiateCaseRoutingRequestHandler` | `ConfirmEvidenceUploadHandler` |
| business.query | `GetRoutingTargetUnitsQueryHandler` | — |

## Notes

- Package names are lowercase: `webmodels`, `docentities` (Java convention).
- Do not return `docentities` from controller — map to `webmodels` first.
- `domain/` is not `docentities`: no direct DB mapping (status enums, scoring rules).
