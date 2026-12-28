# Module layout (team convention)

`reportCase` is organized by feature folder. The other modules keep a layer layout.

## reportCase

```text
modules/reportCase/
├── InternalReportCaseController.java   # claim, staff, status, closure, handoff, reporter decrypt
├── lifecycle/                          # submit, list, detail, claim, assign, staff, status, unit queue
├── note/
├── routing/
├── closure/
├── category/
├── reporter/
├── activity/
└── unit/
```

Each feature folder holds that feature's controllers, request and response types, entities, repositories, handlers, and services together. Java packages follow the folders, for example `com.crime_report.modules.reportCase.note`.

`InternalReportCaseController` stays at the `reportCase` root because it already serves several of those features.

- `lifecycle`: submit, list, detail, claim, assign, staff, status, unit queue, citizen case controller, case repository, list filters, `CaseAccessPolicy`, `CommanderStaffPolicy`
- `note`: note controller, handlers, repositories, rows, sanitizer, note policy
- `routing`: routing controller, reroute, escalation, handoff, routing policy, target resolver
- `closure`: closure attachment controller, close, reopen, closure repositories and policy
- `category`: admin and public category controllers, category handlers, category entity and audit
- `reporter`: decrypt handler, decrypt request and response, access-log writer and repository
- `activity`: live notification controller, SSE filter, outbox relay, broadcaster, timeline, event mappers
- `unit`: police-unit controller, repository, row, list handler, unit level and type

## Other modules

`auth`, `anonymity`, `evidence`, `urgencyscoring`, `dispatch`, `caselocking`, `location`, and `dashboard` keep one layer tree:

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
├── service/                 # Module infra (EvidenceStorageService, upload orchestrator) — optional
├── config/                  # Spring configuration — optional
└── security/                # Module security filters and helpers — optional
```

A module includes only the layers it uses. Tests sit beside the layer they cover.

## Data flow

```text
Frontend JSON
    → controller (@PreAuthorize, @Valid)
    → request type
    → handler (domain validation + logic)
    → repository / entity
    → PostgreSQL

Response: entity/domain → response type → controller → JSON
```

In the layered modules, request and response types live in `webmodels`, and entities live in `docentities`. In `reportCase`, those types live in the feature folder.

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
| Mapping | request type → Command/Query | `new InitiateCaseRoutingRequestCommand(...)` |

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
| **Request shape** | request DTO + `@Valid` on controller | Jakarta Bean Validation | `MethodArgumentNotValidException` → `errors[]` (all fields) |
| **Domain rules** | private method on handler, or a shared `*Validator` when reused | `shared.validation.ValidationErrors` | `ValidatorException` → `errors[]` via `Errors.badRequest` |

### `ValidationErrors` (domain layer)

```java
ValidationErrors.create()
    .addIf(caseRow.assignedUnitId() == null, RoutingErrors.ROUTING_SOURCE_UNIT_REQUIRED)
    .addIf(hasPendingRouting(caseRow, caseId), RoutingErrors.ROUTING_REQUEST_PENDING)
    .throwIfAny();
```

- Use `addIf` for independent checks.
- Throw once with every collected `ErrorItem`.
- Keep validation in a **private method on the handler** when it is small and used once; extract a shared `*Validator` when shared or non-trivial.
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

| Kind | reportCase | evidence |
|---|---|---|
| controller | `InternalCaseRoutingController` in `routing` | `EvidenceController` |
| request / response | `InitiateCaseRoutingRequest` in `routing` | `InitiateEvidenceUploadRequest` in `webmodels` |
| entity / repository | `CrimeCategoryEntity` in `category` | `EvidenceFileEntity` in `docentities` |
| domain rule | `InternalCaseStatus` in `lifecycle` | `EvidenceUploadStatus` in `domain` |
| handler | `InitiateCaseRoutingRequestHandler` in `routing` | `ConfirmEvidenceUploadHandler` |
| policy / infra | `CaseRoutingPolicy` in `routing` | `EvidenceStorageService` (local / S3), upload orchestrator |

## Notes

- Package names are lowercase: `webmodels`, `docentities` (Java convention).
- Do not return entities from a controller — map to a response type first.
- Domain types are not table mappings: status enums, scoring rules, and similar stay out of the persistence types.
