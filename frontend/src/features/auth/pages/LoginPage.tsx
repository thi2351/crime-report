import { useState } from 'react';
import { Link, useNavigate, useSearchParams } from 'react-router-dom';

import { useAuth } from '@/features/auth/AuthProvider';
import { getStoredUser } from '@/features/auth/authStorage';
import { resolveLoginDestination } from '@/features/auth/userRouting';
import { ApiError } from '@/shared/api/types';
import { AuthBrandPanel, AuthFormPanel } from '@/shared/layout/AuthBrandPanel';
import { Alert, AlertDescription } from '@/components/ui/alert';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Label } from '@/components/ui/label';

export function LoginPage() {
  const { login } = useAuth();
  const navigate = useNavigate();
  const [searchParams] = useSearchParams();
  const [username, setUsername] = useState('');
  const [password, setPassword] = useState('');
  const [error, setError] = useState<string | null>(null);
  const [loading, setLoading] = useState(false);

  const sessionExpired = searchParams.get('session') === 'expired';

  function isSafeReturnUrl(url: string): boolean {
    return url.startsWith('/') && !url.startsWith('//');
  }

  async function handleSubmit(event: React.FormEvent) {
    event.preventDefault();
    setError(null);
    setLoading(true);
    try {
      const route = await login({ username, password });
      const raw = searchParams.get('returnUrl');
      const returnUrl = raw ? decodeURIComponent(raw) : null;
      const user = getStoredUser();
      const destination =
        user != null
          ? resolveLoginDestination(user, returnUrl, isSafeReturnUrl)
          : route;
      navigate(destination, { replace: true });
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Đăng nhập thất bại');
    } finally {
      setLoading(false);
    }
  }

  return (
    <div className="flex min-h-screen">
      <AuthBrandPanel />
      <AuthFormPanel>
        <h2 className="mb-1.5 text-[22px] font-bold text-foreground">Đăng nhập</h2>
        <p className="mb-7 text-[13.5px] text-muted-foreground">
          Truy cập hệ thống báo cáo tố giác
        </p>

        <form className="flex flex-col gap-3.5" onSubmit={handleSubmit}>
          {sessionExpired && !error && (
            <Alert>
              <AlertDescription>Phiên đăng nhập đã hết hạn. Vui lòng đăng nhập lại.</AlertDescription>
            </Alert>
          )}
          {error && (
            <Alert variant="destructive">
              <AlertDescription>{error}</AlertDescription>
            </Alert>
          )}
          <div>
            <Label htmlFor="username" className="mb-1.5 text-[12.5px] font-medium text-foreground/80">
              Tên đăng nhập
            </Label>
            <Input
              id="username"
              autoComplete="username"
              value={username}
              onChange={(e) => setUsername(e.target.value)}
              className="h-10 bg-input-background"
              required
            />
          </div>
          <div>
            <div className="mb-1.5 flex items-baseline justify-between">
              <Label htmlFor="password" className="text-[12.5px] font-medium text-foreground/80">
                Mật khẩu
              </Label>
            </div>
            <Input
              id="password"
              type="password"
              autoComplete="current-password"
              value={password}
              onChange={(e) => setPassword(e.target.value)}
              className="h-10 bg-input-background"
              required
            />
          </div>
          <Button type="submit" className="mt-0.5 h-[42px] w-full" disabled={loading}>
            {loading ? 'Đang đăng nhập…' : 'Đăng nhập'}
          </Button>
        </form>

        <p className="mt-5 text-center text-[13px] text-muted-foreground">
          Chưa có tài khoản?{' '}
          <Link className="font-semibold text-foreground hover:underline" to="/register">
            Đăng ký
          </Link>
        </p>
      </AuthFormPanel>
    </div>
  );
}
