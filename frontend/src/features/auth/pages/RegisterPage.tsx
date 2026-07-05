import { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';

import { useAuth } from '@/features/auth/AuthProvider';
import { ApiError } from '@/shared/api/types';
import { AuthBrandPanel, AuthFormPanel } from '@/shared/layout/AuthBrandPanel';
import { Alert, AlertDescription } from '@/components/ui/alert';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Label } from '@/components/ui/label';

export function RegisterPage() {
  const { register } = useAuth();
  const navigate = useNavigate();
  const [form, setForm] = useState({
    username: '',
    email: '',
    password: '',
    fullName: '',
    phoneNumber: '',
    address: '',
  });
  const [error, setError] = useState<string | null>(null);
  const [loading, setLoading] = useState(false);

  function updateField(field: keyof typeof form, value: string) {
    setForm((prev) => ({ ...prev, [field]: value }));
  }

  async function handleSubmit(event: React.FormEvent) {
    event.preventDefault();
    setError(null);
    setLoading(true);
    try {
      const route = await register({
        username: form.username,
        email: form.email,
        password: form.password,
        fullName: form.fullName,
        phoneNumber: form.phoneNumber,
        address: form.address || undefined,
      });
      navigate(route, { replace: true });
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Đăng ký thất bại');
    } finally {
      setLoading(false);
    }
  }

  return (
    <div className="flex min-h-screen">
      <AuthBrandPanel />
      <AuthFormPanel>
        <h2 className="mb-1.5 text-[22px] font-bold text-foreground">Đăng ký</h2>
        <p className="mb-7 text-[13.5px] text-muted-foreground">
          Tạo tài khoản để gửi báo cáo tố giác
        </p>

        <form className="flex flex-col gap-3.5" onSubmit={handleSubmit}>
          {error && (
            <Alert variant="destructive">
              <AlertDescription>{error}</AlertDescription>
            </Alert>
          )}
          {(
            [
              ['fullName', 'Họ và tên', 'text'],
              ['username', 'Tên đăng nhập', 'text'],
              ['email', 'Email', 'email'],
              ['phoneNumber', 'Số điện thoại', 'tel'],
              ['address', 'Địa chỉ (tuỳ chọn)', 'text'],
              ['password', 'Mật khẩu', 'password'],
            ] as const
          ).map(([field, label, type]) => (
            <div key={field}>
              <Label htmlFor={field} className="mb-1.5 text-[12.5px] font-medium text-foreground/80">
                {label}
              </Label>
              <Input
                id={field}
                type={type}
                value={form[field]}
                onChange={(e) => updateField(field, e.target.value)}
                className="h-10 bg-input-background"
                required={field !== 'address'}
                minLength={field === 'password' ? 8 : undefined}
              />
            </div>
          ))}
          <Button type="submit" className="mt-0.5 h-[42px] w-full" disabled={loading}>
            {loading ? 'Đang đăng ký…' : 'Đăng ký'}
          </Button>
        </form>

        <p className="mt-5 text-center text-[13px] text-muted-foreground">
          Đã có tài khoản?{' '}
          <Link className="font-semibold text-foreground hover:underline" to="/login">
            Đăng nhập
          </Link>
        </p>
      </AuthFormPanel>
    </div>
  );
}
