# Crime Report — What the app does

## Core purpose

**Crime Report** is a digital channel for reporting crimes and public-order incidents to the police. Citizens submit structured reports online—crime type, description, time, location, urgency indicators, and optional photo/video evidence—then track progress through a simplified public status.

On the police side, the system manages the **full internal lifecycle** of each case: intake, verification, assignment to units and officers, investigation handoff, and resolution. It scores urgency from **admin-configurable rules** (category base score + citizen criterion weights), routes urgent ongoing cases to provincial duty desks when appropriate, routes other cases by geography (PostGIS), protects reporter identity through encryption, and keeps an audit trail of status changes.

The app is built as a modular monolith: a React web frontend and a Spring Boot API backed by PostgreSQL. Citizen submit triggers **synchronous** unit-queue dispatch in the API; background jobs (evidence reconciliation, dashboard refresh, urgency re-score) are deferred to future stories.

---

## Who uses it

| User | Role | What they do |
|------|------|----------------|
| **Citizen** | `CITIZEN` | Register, submit reports, upload evidence, view **their own** cases and public status (Received → Under review → In progress → Completed / Rejected). Reporter details can be encrypted; citizens see only what they entered. |
| **Duty officer** | `DUTY_OFFICER` | Work the **officer queue** for their jurisdiction: list assigned cases, open case detail, update status, upload internal evidence. First line of verification after auto-dispatch. |
| **Investigator** | `INVESTIGATOR` | Take cases transferred to investigation (`TRANSFERRED_TO_INVESTIGATION`), verify facts, use case locking while working, add evidence with visibility controls. |
| **Dispatcher** | `DISPATCHER` | Run assignment logic—match cases to on-duty officers/units using the dispatch matrix and ward geography. |
| **Commander** | `COMMANDER` | Oversight across the force: dashboards, heatmaps, and system-wide visibility (planned / partial). |
| **Administrator** | `ADMIN` | Manage master data (e.g. crime categories), users, and configuration. |
| **System** | `SYSTEM` (internal) | Reserved for future background processing (evidence reconciliation, notifications). Dispatch runs synchronously in the API today. |

Citizen and officer accounts are separate: a logged-in citizen cannot access internal tools; officers access cases only within their **jurisdiction** (province / district / ward), unless they hold a broader role such as commander or admin.

---

## End-to-end flow (simplified)

```text
Citizen submits report (+ evidence)
        ↓
Case created (internal: NEW) → urgency scored → auto-dispatched to duty officer
        ↓
Officer verifies (VERIFYING) → may transfer to investigation unit (TRANSFERRED_TO_INVESTIGATION)
        ↓
Investigator works case → resolved (RESOLVED) or marked spam (SPAM)
        ↓
Citizen sees mapped public status at each stage
```

---

## Moving a case between units (three distinct intents)

Officers must choose the right action; the system enforces different rules for each.

| Intent | When | Target | Workflow | Assignee after |
|--------|------|--------|----------|----------------|
| **Jurisdiction reroute** | `VERIFYING` — wrong ward | Other ward CAP in same province | Pending acceptance (`WAITING_FOR_TRANSFER`) | Duty officer at target ward |
| **Supervisory escalation** | `VERIFYING` or `TRANSFERRED_TO_INVESTIGATION` — needs provincial command | Provincial unit only | Pending acceptance | Duty officer (verify phase) or investigator (investigation phase) |
| **Investigation handoff** | `VERIFYING` — facts verified (CAP phường, primary officer) | Ward general `INVESTIGATION_OFFICE` or provincial specialized office (by category) | Pending acceptance (`WAITING_FOR_TRANSFER`) | Auto-staffed investigator at target unit after accept |

**Not interchangeable:** reroute does not change investigation phase; escalation does not replace investigation handoff; handoff does not fix geographic mis-dispatch.

API surface:

- Reroute / escalate: `POST /api/internal/report-cases/{id}/routing-requests` (targets from `routing-target-units`)
- Investigation handoff: `POST /api/internal/report-cases/{id}/investigation-handoff-requests` (targets from `investigation-target-units`); accept/reject via `/api/internal/routing-requests`

See [`_bmad-output/specs/spec-investigation-handoff/SPEC.md`](_bmad-output/specs/spec-investigation-handoff/SPEC.md).

Urgency scoring and intake routing: [`docs/features/06-urgency-scoring-routing.md`](docs/features/06-urgency-scoring-routing.md).

---

## What is in scope today (MVP)

- Citizen report wizard, evidence upload, and “my reports”
- Internal officer case list and read-only detail (Epic 9)
- Officer evidence upload with visibility (Epic 9)
- Auth, roles, permissions, and jurisdiction-based access
- Rule-based urgency scoring (admin-configurable) and smart intake routing (CRITICAL + happening now → provincial)
- Auto-dispatch to duty officers; investigator seed data for demo
- Case status transitions toward investigation (in progress)

Out of scope or later: full commander dashboard, identity-decrypt for privileged roles, mobile apps, and integration with external police case systems.
