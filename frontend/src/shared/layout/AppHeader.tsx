import { useEffect, useState } from 'react';
import { Link, NavLink, useLocation, useNavigate } from 'react-router-dom';
import { LogOut, Menu, Shield } from 'lucide-react';

import { useAuth } from '@/features/auth/AuthProvider';
import type { UserProfile } from '@/shared/api/types';
import { cn } from '@/lib/utils';

type AppRole =
  | 'admin'
  | 'commander'
  | 'investigator'
  | 'duty_officer'
  | 'citizen';

type NavItem = {
  label: string;
  path: string;
};

const ROLE_LABEL: Record<AppRole, string> = {
  admin: 'Quản trị viên',
  commander: 'Chỉ huy',
  investigator: 'Điều tra viên',
  duty_officer: 'Cảnh sát trực ban',
  citizen: 'Công dân',
};

const NAV_BY_ROLE: Record<AppRole, NavItem[]> = {
  citizen: [
    { label: 'Trang chủ', path: '/' },
    { label: 'Báo cáo của tôi', path: '/my-reports' },
  ],
  duty_officer: [{ label: 'Hàng đợi vụ việc', path: '/internal/cases' }],
  investigator: [{ label: 'Hàng đợi vụ việc', path: '/internal/cases' }],
  commander: [
    { label: 'Bảng điều hành', path: '/internal/dashboard' },
    { label: 'Hàng đợi vụ việc', path: '/internal/cases' },
  ],
  admin: [
    { label: 'Danh mục tội phạm', path: '/admin/categories' },
    { label: 'Tiêu chí nguy cấp', path: '/admin/urgency-criteria' },
    { label: 'Chấm điểm nguy cấp', path: '/admin/urgency-scoring' },
  ],
};

function deriveRole(user: UserProfile): AppRole {
  const roles = user.roles ?? [];
  const permissions = user.permissions ?? [];
  if (permissions.includes('crime_category:manage') || roles.includes('ADMIN')) {
    return 'admin';
  }
  if (roles.includes('COMMANDER')) {
    return 'commander';
  }
  if (roles.includes('INVESTIGATOR')) {
    return 'investigator';
  }
  if (roles.includes('DUTY_OFFICER')) {
    return 'duty_officer';
  }
  return 'citizen';
}

export function AppHeader() {
  const { user, logout } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const [menuOpen, setMenuOpen] = useState(false);

  useEffect(() => {
    setMenuOpen(false);
  }, [location.pathname]);

  if (!user) {
    return null;
  }

  const role = deriveRole(user);
  const navItems = NAV_BY_ROLE[role];

  function handleLogout() {
    logout();
    navigate('/login');
  }

  return (
    <header className="fixed inset-x-0 top-0 z-50 flex h-14 items-center bg-primary px-4 text-white shadow-md md:px-6">
      <Link
        to={navItems[0]?.path ?? '/'}
        className="flex shrink-0 items-center gap-2"
      >
        <Shield className="h-5 w-5 text-accent" />
        <span className="hidden text-sm font-semibold uppercase tracking-wide sm:block">
          CRMS
        </span>
        <span className="mx-1 hidden text-white/40 md:block">|</span>
        <span className="hidden text-sm text-white/70 md:block">
          Hệ thống quản lý báo cáo tội phạm
        </span>
      </Link>

      <nav className="ml-8 hidden flex-1 items-center gap-1 md:flex">
        {navItems.map((item) => (
          <NavLink
            key={item.path}
            to={item.path}
            end={item.path === '/'}
            className={({ isActive }) =>
              cn(
                'rounded px-3 py-1.5 text-sm transition-colors',
                isActive
                  ? 'bg-white/20 text-white'
                  : 'text-white/70 hover:bg-white/10 hover:text-white',
              )
            }
          >
            {item.label}
          </NavLink>
        ))}
      </nav>

      <div className="ml-auto flex items-center gap-3">
        <div className="hidden text-right sm:block">
          <p className="text-xs leading-tight text-white">
            {user.fullName ?? user.username}
          </p>
          <p className="text-xs leading-tight text-white/60">
            {ROLE_LABEL[role]}
          </p>
        </div>
        <button
          type="button"
          onClick={handleLogout}
          className="flex items-center gap-1.5 rounded px-2.5 py-1.5 text-sm text-white/70 transition-colors hover:bg-white/10 hover:text-white"
          aria-label="Đăng xuất"
        >
          <LogOut className="h-4 w-4" />
          <span className="hidden sm:inline">Đăng xuất</span>
        </button>

        {navItems.length > 0 && (
          <button
            type="button"
            className="rounded p-1.5 hover:bg-white/10 md:hidden"
            onClick={() => setMenuOpen((open) => !open)}
            aria-label="Menu"
          >
            <Menu className="h-5 w-5" />
          </button>
        )}
      </div>

      {menuOpen && navItems.length > 0 && (
        <div className="absolute inset-x-0 top-14 border-t border-white/10 bg-primary md:hidden">
          {navItems.map((item) => (
            <NavLink
              key={item.path}
              to={item.path}
              end={item.path === '/'}
              onClick={() => setMenuOpen(false)}
              className={({ isActive }) =>
                cn(
                  'block w-full px-4 py-3 text-left text-sm',
                  isActive
                    ? 'bg-white/10 text-white'
                    : 'text-white/80 hover:bg-white/10',
                )
              }
            >
              {item.label}
            </NavLink>
          ))}
        </div>
      )}
    </header>
  );
}
