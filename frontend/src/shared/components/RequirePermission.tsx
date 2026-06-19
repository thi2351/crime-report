import { Link } from 'react-router-dom';

import { useAuth } from '@/features/auth/AuthProvider';
import { Button } from '@/components/ui/button';
import { Card, CardContent, CardHeader, CardTitle } from '@/components/ui/card';

type RequirePermissionProps = {
  permission: string;
  children: React.ReactNode;
};

export function RequirePermission({
  permission,
  children,
}: RequirePermissionProps) {
  const { user } = useAuth();
  const allowed = user?.permissions?.includes(permission) ?? false;

  if (!allowed) {
    return (
      <div className="flex min-h-[50vh] items-center justify-center p-4">
        <Card className="max-w-md w-full">
          <CardHeader>
            <CardTitle>Không có quyền truy cập</CardTitle>
          </CardHeader>
          <CardContent className="space-y-4">
            <p className="text-muted-foreground">
              Bạn không có quyền truy cập trang này.
            </p>
            <Button variant="outline" asChild>
              <Link to="/">Về trang chủ</Link>
            </Button>
          </CardContent>
        </Card>
      </div>
    );
  }

  return children;
}
