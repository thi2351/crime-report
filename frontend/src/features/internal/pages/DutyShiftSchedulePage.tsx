import { Navigate } from 'react-router-dom';

/** @deprecated Merged into DispatchRosterPage — kept for route redirect only. */
export function DutyShiftSchedulePage() {
  return <Navigate to="/internal/roster" replace />;
}
