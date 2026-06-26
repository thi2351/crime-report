import { Navigate } from 'react-router-dom';

import { useAuth } from '@/features/auth/AuthProvider';
import { isCitizenUser, resolvePostLoginRoute } from '@/features/auth/userRouting';

export function RequireCitizen({ children }: { children: React.ReactNode }) {
  const { user } = useAuth();

  if (user && !isCitizenUser(user)) {
    return <Navigate to={resolvePostLoginRoute(user)} replace />;
  }

  return children;
}
