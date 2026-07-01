import { useEffect, useRef, useState } from 'react';
import { NavLink, useLocation, useNavigate } from 'react-router-dom';
import { CalendarDays, FileText, Gauge, LayoutGrid, ListChecks, LogOut, Menu, Users, X } from 'lucide-react';

import { useAuth } from '@/features/auth/AuthProvider';
import { getStoredUser } from '@/features/auth/authStorage';
import { canResolveRouting } from '@/features/internal/internalCaseAccess';
import { usePendingRoutingRequests } from '@/features/internal/hooks/usePendingRoutingRequests';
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
  const [userMenuOpen, setUserMenuOpen] = useState(false);
  const userMenuRef = useRef<HTMLDivElement>(null);
  const hasRoutingPermission = variant === 'internal' && canResolveRouting();
  const { items: pendingRouting } = usePendingRoutingRequests(hasRoutingPermission);

  useEffect(() => {
    onMobileClose();
    setUserMenuOpen(false);
  }, [location.pathname, onMobileClose]);

  useEffect(() => {
    if (!userMenuOpen) return;
    function handleClickOutside(event: MouseEvent) {
      if (userMenuRef.current && !userMenuRef.current.contains(event.target as Node)) {
        setUserMenuOpen(false);
      }
    }
    document.addEventListener('mousedown', handleClickOutside);
    return () => document.removeEventListener('mousedown', handleClickOutside);
  }, [userMenuOpen]);

  if (!user) return null;

  const role = deriveRole(user);
  const displayName = user.fullName ?? user.username;
  const pendingCount = pendingRouting.length;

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
          <>
            <NavLink to="/admin/categories" className={navClass}>
              <LayoutGrid className="h-3.5 w-3.5" />
              <span className="flex-1">Danh mục tội phạm</span>
            </NavLink>
            <NavLink to="/admin/urgency-criteria" className={navClass}>
              <ListChecks className="h-3.5 w-3.5" />
              <span className="flex-1">Tiêu chí nguy cấp</span>
            </NavLink>
            <NavLink to="/admin/urgency-scoring" className={navClass}>
              <Gauge className="h-3.5 w-3.5" />
              <span className="flex-1">Chấm điểm nguy cấp</span>
            </NavLink>
          </>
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
            {getStoredUser()?.permissions?.includes('unit_shift:read') && (
              <NavLink to="/internal/roster" className={navClass}>
                <Users className="h-3.5 w-3.5" />
                <span className="flex-1">Lịch ca trực</span>
              </NavLink>
            )}
            {getStoredUser()?.permissions?.includes('unit_shift:modify') && (
              <NavLink to="/internal/schedule" className={navClass}>
                <CalendarDays className="h-3.5 w-3.5" />
                <span className="flex-1">Sắp xếp ca trực</span>
              </NavLink>
            )}
            {(role === 'commander' || getStoredUser()?.permissions?.includes('report_case:read')) && (
              <NavLink to="/internal/dashboard" className={navClass}>
                <LayoutGrid className="h-3.5 w-3.5" />
                <span className="flex-1">Bảng điều hành</span>
              </NavLink>
            )}
          </>
        )}
      </nav>

      <div className="relative border-t border-white/10 px-4 py-3.5" ref={userMenuRef}>
        <button
          type="button"
          onClick={() => setUserMenuOpen((open) => !open)}
          className="flex w-full items-center gap-2 rounded-md px-1 py-1 text-left hover:bg-white/5"
          aria-expanded={userMenuOpen}
          aria-haspopup="menu"
        >
          <UserAvatar name={displayName} size="sm" variant="dark" />
          <div className="min-w-0 flex-1">
            <p className="truncate text-xs font-medium text-white/85">{displayName}</p>
            <p className="text-[10px] text-white/30">{ROLE_LABEL[role]}</p>
          </div>
        </button>
        {userMenuOpen && (
          <div
            role="menu"
            className="absolute bottom-full left-4 right-4 mb-1 overflow-hidden rounded-md border border-white/10 bg-primary shadow-lg"
          >
            <button
              type="button"
              role="menuitem"
              onClick={handleLogout}
              className="flex w-full items-center gap-2 px-3 py-2 text-[11px] text-white/70 hover:bg-white/10 hover:text-white"
            >
              <LogOut className="h-3.5 w-3.5" />
              Đăng xuất
            </button>
          </div>
        )}
      </div>
    </>
  );

  return (
    <>
      {mobileOpen && (
        <button
          type="button"
          className="fixed inset-0 z-40 bg-black/50 md:hidden"
          onClick={onMobileClose}
          aria-label="Đóng menu"
        />
      )}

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
