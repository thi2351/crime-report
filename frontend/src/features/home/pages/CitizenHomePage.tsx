import { Link } from 'react-router-dom';

import { useAuth } from '@/features/auth/AuthProvider';
import { Button } from '@/components/ui/button';

export function CitizenHomePage() {
  const { user } = useAuth();

  return (
    <div className="mx-auto max-w-lg px-4 py-6">
      <h1 className="text-[28px] font-bold leading-tight text-primary">
        Xin chào, {user?.fullName ?? user?.username}
      </h1>
      <p className="mt-2 text-lg text-muted-foreground">
        Bạn có thể gửi báo cáo mới hoặc theo dõi các báo cáo đã gửi.
      </p>
      <div className="mt-8 space-y-3">
        <Button className="w-full" asChild>
          <Link to="/report/new">Báo cáo mới</Link>
        </Button>
        <Button variant="outline" className="w-full" asChild>
          <Link to="/my-reports">Báo cáo của tôi</Link>
        </Button>
      </div>
    </div>
  );
}
