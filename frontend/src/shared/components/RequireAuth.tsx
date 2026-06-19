import { Navigate, useLocation } from 'react-router-dom';

import { useAuth } from '@/features/auth/AuthProvider';

export function RequireAuth({ children }: { children: React.ReactNode }) {
  const { isAuthenticated } = useAuth();
  const location = useLocation();

  if (!isAuthenticated) {
    const returnUrl = encodeURIComponent(
      `${location.pathname}${location.search}`,
    );
    return <Navigate to={`/login?returnUrl=${returnUrl}`} replace />;
  }

  return children;
}
