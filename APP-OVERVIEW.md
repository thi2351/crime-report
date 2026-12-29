# Crime Report — What the app does

## Core purpose

**Crime Report** is a digital channel for reporting crimes and public-order incidents to the police. Citizens submit structured reports online (crime type, description, time, location, urgency questions, and optional photo, video or audio evidence), then track progress through a simplified public status.

On the police side, the system manages the **full internal lifecycle** of each case: intake, verification, investigation handoff and resolution. It scores urgency from **admin-configurable rules** (category base score + criterion weights). It sends each case to the queue of a police unit: urgent cases that are still happening go to the provincial unit, other cases go to the ward where the incident happened. An officer of that unit then claims the case. The system also encrypts reporter identity and keeps a timeline of case events.

The app is a modular monolith: a React web frontend and a Spring Boot API backed by PostgreSQL. Scoring happens while the report is saved. Routing to the unit queue runs after that save commits. There is no separate worker or job queue.

---

## Who uses it

| User | Role | What they do |
|------|------|----------------|
| **Citizen** | `CITIZEN` | Register, submit reports, upload evidence, view **their own** cases and public status (Received → Under review → In progress → Completed / Rejected). |
| **Duty officer** | `DUTY_OFFICER` | See the queue of new cases for their unit, **claim** a case while on duty, verify it, add notes and evidence, ask for a transfer, escalation or investigation handoff. |
| **Investigator** | `INVESTIGATOR` | Accept handoffs for their unit, **claim** cases transferred to investigation while on duty, investigate and close them. |
| **Dispatcher** | `DISPATCHER` | Read cases in scope, read the duty roster, and hold an edit lock. The role cannot assign staff. Demo login: `dispatcher.demo`. |
| **Commander** | `COMMANDER` | Oversee cases in their scope, assign or change the officer on a case, manage duty shifts, view the Grafana dashboard. |
| **Administrator** | `ADMIN` | Manage crime categories and urgency rules. Sees all areas. |

Citizen and officer accounts are separate: a logged-in citizen cannot access internal tools. Officers see cases only within their **jurisdiction**. A jurisdiction covers a ward, a province or everything.

---

## End-to-end flow (simplified)

```text
Citizen submits report (+ evidence)
        ↓
Case created (NEW), urgency scored
        ↓
Case placed in a unit queue, with no officer assigned
        ↓
On-duty officer of that unit claims it (VERIFYING)
        ↓
Resolved at the ward (RESOLVED), marked as spam (SPAM), or handed over:
        ↓
Handoff requested (WAITING_FOR_TRANSFER) → investigation unit accepts
        ↓
Case waits unassigned (TRANSFERRED_TO_INVESTIGATION) → on-duty investigator claims it
        ↓
Investigator works the case → RESOLVED or SPAM

Citizen sees the mapped public status at each stage
```

If no matching police unit exists, the case stays `NEW` without a unit.

---

## Moving a case between units (three distinct intents)

Officers must choose the right action. The system enforces different rules for each. The target unit must accept every request. Until then the case is `WAITING_FOR_TRANSFER`. If the target unit rejects the request, the case returns to the unit that sent it.

| Intent | When | Target | After acceptance |
|--------|------|--------|------------------|
| **Jurisdiction reroute** | `VERIFYING`, wrong ward | Another ward unit in the same province | `VERIFYING`, no officer assigned |
| **Supervisory escalation** | `VERIFYING` or `TRANSFERRED_TO_INVESTIGATION`, needs provincial command | Provincial unit only | Same status as before, no officer assigned |
| **Investigation handoff** | `VERIFYING`, facts verified (requested by the primary officer at a ward police unit) | Ward investigation office, or a specialized provincial office for the category | `TRANSFERRED_TO_INVESTIGATION`, no officer assigned until an investigator claims the case |

**Not interchangeable:** reroute does not start an investigation, escalation does not replace the investigation handoff, and handoff does not fix a wrong ward.

**Known limit:** only `NEW` and `TRANSFERRED_TO_INVESTIGATION` cases can be claimed. After an accepted reroute, or an escalation during verification, the case is `VERIFYING` without an officer. A commander or administrator must assign one.

API surface:

- Reroute or escalate: `POST /api/internal/report-cases/{caseId}/routing-requests` (targets from `routing-target-units`)
- Investigation handoff: `POST /api/internal/report-cases/{caseId}/investigation-handoff-requests` (targets from `investigation-target-units`)
- Accept or reject: `POST /api/internal/routing-requests/{routingRequestId}/accept` or `/reject`

---

## What is in scope today

- Citizen report wizard, evidence upload and "my reports"
- Internal case list and case detail, with claiming, status changes, notes, supporting staff and closure results
- Reroute, escalation and investigation handoff
- Officer evidence upload with control over what the citizen sees
- Edit lock, so two officers do not edit the same case at the same time
- Login, roles, permissions and jurisdiction-based access
- Encrypted reporter identity, with audited decryption for callers who have `reporter_identity:decrypt`
- Urgency scoring and category management for administrators
- Duty shifts for each unit
- Live updates on the case list, duty roster, and open internal case detail pages
- Commander dashboard, built in Grafana and limited to the user's scope

Out of scope or later: automatic assignment to an officer, mobile apps, and integration with external police systems.
