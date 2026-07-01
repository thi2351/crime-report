import { Route, Routes } from 'react-router-dom';

import { LoginPage } from '@/features/auth/pages/LoginPage';
import { RegisterPage } from '@/features/auth/pages/RegisterPage';
import { AdminCategoriesPage } from '@/features/admin/pages/AdminCategoriesPage';
import { AdminUrgencyCriteriaPage } from '@/features/admin/pages/AdminUrgencyCriteriaPage';
import { AdminUrgencyScoringPage } from '@/features/admin/pages/AdminUrgencyScoringPage';
import { CitizenHomePage } from '@/features/home/pages/CitizenHomePage';
import {
  CommanderDashboardPlaceholderPage,
} from '@/features/internal/pages/PlaceholderPages';
import { InternalCaseDetailPage } from '@/features/internal/pages/InternalCaseDetailPage';
import { DispatchRosterPage } from '@/features/internal/pages/DispatchRosterPage';
import { DutyShiftSchedulePage } from '@/features/internal/pages/DutyShiftSchedulePage';
import { OfficerCasesPage } from '@/features/internal/pages/OfficerCasesPage';
import { CaseDetailPage } from '@/features/report-case/pages/CaseDetailPage';
import { EvidenceUploadPage } from '@/features/report-case/pages/EvidenceUploadPage';
import { MyReportsPage } from '@/features/report-case/pages/MyReportsPage';
import { ReportWizardPage } from '@/features/report-case/pages/ReportWizardPage';
import { RequireAuth } from '@/shared/components/RequireAuth';
import { RequirePermission } from '@/shared/components/RequirePermission';
import { AdminLayout } from '@/shared/layout/AdminLayout';
import { CitizenLayout } from '@/shared/layout/CitizenLayout';
import { InternalLayout } from '@/shared/layout/InternalLayout';
import { NotFoundPage } from '@/shared/pages/NotFoundPage';

export default function App() {
  return (
    <Routes>
      <Route path="/login" element={<LoginPage />} />
      <Route path="/register" element={<RegisterPage />} />

      <Route
        element={
          <RequireAuth>
            <CitizenLayout />
          </RequireAuth>
        }
      >
        <Route path="/" element={<CitizenHomePage />} />
        <Route
          path="/report/new"
          element={
            <RequirePermission permission="report_case:submit_own">
              <ReportWizardPage />
            </RequirePermission>
          }
        />
        <Route
          path="/report/:caseCode/upload"
          element={
            <RequirePermission permission="report_case:submit_own">
              <EvidenceUploadPage />
            </RequirePermission>
          }
        />
        <Route
          path="/my-reports"
          element={
            <RequirePermission permission="report_case:read_own">
              <MyReportsPage />
            </RequirePermission>
          }
        />
        <Route
          path="/my-reports/:caseCode"
          element={
            <RequirePermission permission="report_case:read_own">
              <CaseDetailPage />
            </RequirePermission>
          }
        />
      </Route>

      <Route
        element={
          <RequireAuth>
            <InternalLayout />
          </RequireAuth>
        }
      >
        <Route
          path="/internal/cases"
          element={
            <RequirePermission permission="report_case:read">
              <OfficerCasesPage />
            </RequirePermission>
          }
        />
        <Route
          path="/internal/cases/:caseId"
          element={
            <RequirePermission permission="report_case:read">
              <InternalCaseDetailPage />
            </RequirePermission>
          }
        />
        <Route
          path="/internal/dashboard"
          element={<CommanderDashboardPlaceholderPage />}
        />
        <Route
          path="/internal/roster"
          element={
            <RequirePermission permission="unit_shift:read">
              <DispatchRosterPage />
            </RequirePermission>
          }
        />
        <Route
          path="/internal/schedule"
          element={
            <RequirePermission permission="unit_shift:modify">
              <DutyShiftSchedulePage />
            </RequirePermission>
          }
        />
      </Route>

      <Route
        element={
          <RequireAuth>
            <AdminLayout />
          </RequireAuth>
        }
      >
        <Route
          path="/admin/categories"
          element={
            <RequirePermission permission="crime_category:manage">
              <AdminCategoriesPage />
            </RequirePermission>
          }
        />
        <Route
          path="/admin/urgency-criteria"
          element={
            <RequirePermission permission="crime_category:manage">
              <AdminUrgencyCriteriaPage />
            </RequirePermission>
          }
        />
        <Route
          path="/admin/urgency-scoring"
          element={
            <RequirePermission permission="crime_category:manage">
              <AdminUrgencyScoringPage />
            </RequirePermission>
          }
        />
      </Route>

      <Route path="*" element={<NotFoundPage />} />
    </Routes>
  );
}
