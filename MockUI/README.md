# MockUI — Crime Report UI snapshot

Snapshot of the production frontend UI (`../frontend/`) for design exploration in external tools (v0, Figma-to-code, etc.) without touching the main app.

**Created:** 2026-06-24  
**Source:** `frontend/` (React 19 + Vite + Tailwind v4 + shadcn/ui)

## Quick start

```bash
cd MockUI
npm install
cp .env.example .env   # optional — set VITE_API_BASE_URL if you need live API
npm run dev
```

Dev server runs on the same port Vite picks (usually `5173`). Login requires a running backend unless you mock auth.

## Design system

| Asset | Path |
|-------|------|
| CSS tokens (colors, radius) | `src/shared/styles/tokens.css` |
| Global styles + Tailwind | `src/index.css` |
| shadcn config | `components.json` |
| UI primitives | `src/components/ui/` |
| Status badges / shared | `src/shared/components/` |
| Internal officer styling helpers | `src/features/internal/internalCaseUi.ts` |

**Primary palette:** navy `--primary` (214 52% 24%), gold `--accent`, semantic success/warning/destructive tokens.

**Note:** Internal officer pages still mix design tokens with hard-coded hex (`#1E3A5F`, `#D8DEE6`) in `internalCaseUi.ts` — good candidates for redesign here first.

## Screen map

| Route | Page component |
|-------|----------------|
| `/login` | `features/auth/pages/LoginPage.tsx` |
| `/register` | `features/auth/pages/RegisterPage.tsx` |
| `/` | `features/home/pages/CitizenHomePage.tsx` |
| `/report/new` | `features/report-case/pages/ReportWizardPage.tsx` |
| `/report/:caseCode/upload` | `features/report-case/pages/EvidenceUploadPage.tsx` |
| `/my-reports` | `features/report-case/pages/MyReportsPage.tsx` |
| `/my-reports/:caseCode` | `features/report-case/pages/CaseDetailPage.tsx` |
| `/internal/cases` | `features/internal/pages/OfficerCasesPage.tsx` |
| `/internal/cases/:caseId` | `features/internal/pages/InternalCaseDetailPage.tsx` |
| `/internal/dashboard` | `features/internal/pages/PlaceholderPages.tsx` |
| `/admin/categories` | `features/admin/pages/AdminCategoriesPage.tsx` |

**Layouts:** `src/shared/layout/` — `AppShell`, `AppHeader`, `CitizenLayout`, `InternalLayout`, `AdminLayout`.

## Syncing changes back

When you are happy with MockUI changes, copy the relevant files back into `frontend/` (same relative paths under `src/`). Typical merge targets:

- `src/shared/styles/tokens.css`
- `src/shared/layout/*`
- `src/components/ui/*`
- `src/features/**/pages/*`
- `src/features/internal/internalCaseUi.ts`

Do **not** overwrite API clients unless you intentionally changed contracts.

## What is included

Full Vite app: pages, layouts, shadcn components, auth wiring, and API clients (for live preview). Excluded: `node_modules`, `dist`, `package-lock.json`, `.env`.
