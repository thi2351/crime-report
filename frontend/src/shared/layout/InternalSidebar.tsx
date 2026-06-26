import { useEffect, useState } from 'react';
import { NavLink, useLocation, useNavigate } from 'react-router-dom';
import { FileText, LayoutGrid, LogOut, Menu, X } from 'lucide-react';

import { useAuth } from '@/features/auth/AuthProvider';
import { getStoredUser } from '@/features/auth/authStorage';
import { listPendingRoutingRequests } from '@/features/internal/api/internalCaseApi';
import { CrmsLogo } from '@/shared/components/CrmsLogo';
import { UserAvatar } from '@/shared/components/UserAvatar';
import { cn } from '@/lib/utils';

type AppRole = 'admin' | 'commander' | 'investigator' | 'duty_officer';

const ROLE_LABEL: Record<AppRole, string> = {
  admin: 'Quản trị viên',
  commander: 'Chỉ huy',
  investigator: 'Điều tra viên',
  duty_officer: 'Cảnh sát trực ban',
};

function deriveRole(user: { roles?: string[]; permissions?: string[] }): AppRole {
  const roles = user.roles ?? [];
  const permissions = user.permissions ?? [];
  if (permissions.includes('crime_category:manage') || roles.includes('ADMIN')) return 'admin';
  if (roles.includes('COMMANDER')) return 'commander';
  if (roles.includes('INVESTIGATOR')) return 'investigator';
  return 'duty_officer';
}

type InternalSidebarProps = {
  variant?: 'internal' | 'admin';
  mobileOpen: boolean;
  onMobileClose: () => void;
};

export function InternalSidebar({
  variant = 'internal',
  mobileOpen,
  onMobileClose,
}: InternalSidebarProps) {
  const { user, logout } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const [pendingCount, setPendingCount] = useState(0);

  useEffect(() => {
    onMobileClose();
  }, [location.pathname, onMobileClose]);

  useEffect(() => {
    if (variant !== 'internal') return;
    const canReroute = getStoredUser()?.permissions?.includes('report_case:reroute');
    if (!canReroute) return;
    listPendingRoutingRequests()
      .then((items) => setPendingCount(items.length))
      .catch(() => setPendingCount(0));
  }, [variant, location.pathname]);

  if (!user) return null;

  const role = deriveRole(user);
  const displayName = user.fullName ?? user.username;

  function handleLogout() {
    logout();
    navigate('/login');
  }

  const navClass = ({ isActive }: { isActive: boolean }) =>
    cn(
      'flex items-center gap-2 rounded-md border-l-2 px-2.5 py-2 text-[12.5px] transition-colors',
      isActive
        ? 'border-accent bg-white/10 font-medium text-white'
        : 'border-transparent text-white/70 hover:bg-white/5 hover:text-white',
    );

  const sidebarContent = (
    <>
      <div className="border-b border-white/10 px-4 py-4">
        <CrmsLogo variant="light" size="md" />
        <p className="mt-1 text-[9.5px] text-white/30">Quản lý Báo cáo</p>
      </div>

      <nav className="flex flex-1 flex-col gap-0.5 p-2">
        {variant === 'admin' ? (
          <NavLink to="/admin/categories" className={navClass}>
            <LayoutGrid className="h-3.5 w-3.5" />
            <span className="flex-1">Danh mục tội phạm</span>
          </NavLink>
        ) : (
          <>
            <NavLink to="/internal/cases" className={navClass}>
              <FileText className="h-3.5 w-3.5" />
              <span className="flex-1">Hàng đợi vụ việc</span>
              {pendingCount > 0 && (
                <span className="rounded bg-destructive px-1.5 text-[9.5px] font-bold text-white">
                  {pendingCount}
                </span>
              )}
            </NavLink>
            {(role === 'commander' || getStoredUser()?.permissions?.includes('report_case:read')) && (
              <NavLink to="/internal/dashboard" className={navClass}>
                <LayoutGrid className="h-3.5 w-3.5" />
                <span className="flex-1">Bảng điều hành</span>
              </NavLink>
            )}
          </>
        )}
      </nav>

      <div className="border-t border-white/10 px-4 py-4">
        <p className="mb-3 text-[9.5px] font-semibold uppercase tracking-wider text-white/25">
          Hôm nay
        </p>
        <div className="mb-4 grid grid-cols-2 gap-3">
          {[
            { value: '—', label: 'Tổng vụ' },
            { value: '—', label: 'Gán cho tôi' },
            { value: '—', label: 'Khẩn cấp' },
            { value: '—', label: 'Giải quyết' },
          ].map((stat) => (
            <div key={stat.label}>
              <div className="text-xl font-bold text-white">{stat.value}</div>
              <div className="text-[9.5px] text-white/30">{stat.label}</div>
            </div>
          ))}
        </div>
      </div>

      <div className="border-t border-white/10 px-4 py-3.5">
        <div className="mb-2.5 flex items-center gap-2">
          <UserAvatar name={displayName} size="sm" variant="dark" />
          <div className="min-w-0">
            <p className="truncate text-xs font-medium text-white/85">{displayName}</p>
            <p className="text-[10px] text-white/30">{ROLE_LABEL[role]}</p>
          </div>
        </div>
        <button
          type="button"
          onClick={handleLogout}
          className="flex h-7 w-full items-center justify-center gap-1.5 rounded bg-white/5 text-[11px] text-white/40 hover:bg-white/10 hover:text-white/60"
        >
          <LogOut className="h-3 w-3" />
          Đăng xuất
        </button>
      </div>
    </>
  );

  return (
    <>
      {/* Mobile overlay */}
      {mobileOpen && (
        <button
          type="button"
          className="fixed inset-0 z-40 bg-black/50 md:hidden"
          onClick={onMobileClose}
          aria-label="Đóng menu"
        />
      )}

      {/* Mobile drawer */}
      <aside
        className={cn(
          'fixed inset-y-0 left-0 z-50 flex w-[216px] flex-col bg-primary transition-transform md:hidden',
          mobileOpen ? 'translate-x-0' : '-translate-x-full',
        )}
      >
        <button
          type="button"
          className="absolute right-2 top-3 rounded p-1 text-white/60 hover:text-white"
          onClick={onMobileClose}
          aria-label="Đóng"
        >
          <X className="h-5 w-5" />
        </button>
        {sidebarContent}
      </aside>

      {/* Desktop sidebar */}
      <aside className="sticky top-0 hidden h-screen w-[216px] shrink-0 flex-col bg-primary md:flex">
        {sidebarContent}
      </aside>
    </>
  );
}

export function InternalMobileBar({ onOpen }: { onOpen: () => void }) {
  return (
    <div className="flex h-12 items-center border-b border-border bg-card px-4 md:hidden">
      <button
        type="button"
        onClick={onOpen}
        className="rounded p-1.5 text-foreground hover:bg-canvas"
        aria-label="Mở menu"
      >
        <Menu className="h-5 w-5" />
      </button>
      <span className="ml-2 font-mono-case text-xs font-bold tracking-widest text-primary">
        CRMS
      </span>
    </div>
  );
}
