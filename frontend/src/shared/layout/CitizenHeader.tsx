import { Link, NavLink, useLocation, useNavigate } from 'react-router-dom';
import { LogOut, Menu, X } from 'lucide-react';
import { useEffect, useRef, useState } from 'react';

import { useAuth } from '@/features/auth/AuthProvider';
import { CrmsLogo } from '@/shared/components/CrmsLogo';
import { UserAvatar } from '@/shared/components/UserAvatar';
import { cn } from '@/lib/utils';

const NAV_ITEMS = [
  { label: 'Trang chủ', path: '/' },
  { label: 'Báo cáo của tôi', path: '/my-reports' },
];

export function CitizenHeader() {
  const { user, logout } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const [menuOpen, setMenuOpen] = useState(false);
  const [userMenuOpen, setUserMenuOpen] = useState(false);
  const userMenuRef = useRef<HTMLDivElement>(null);

  useEffect(() => {
    setMenuOpen(false);
    setUserMenuOpen(false);
  }, [location.pathname]);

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

  const displayName = user.fullName ?? user.username;

  function handleLogout() {
    logout();
    navigate('/login');
  }

  return (
    <header className="sticky top-0 z-50 flex h-12 items-center border-b border-border bg-card px-6">
      <Link to="/" className="flex shrink-0 items-center gap-2">
        <CrmsLogo variant="dark" size="sm" />
      </Link>

      <div className="mx-2 hidden h-3.5 w-px bg-border md:block" />

      <nav className="hidden items-center gap-0.5 md:flex">
        {NAV_ITEMS.map((item) => (
          <NavLink
            key={item.path}
            to={item.path}
            end={item.path === '/'}
            className={({ isActive }) =>
              cn(
                'rounded px-2.5 py-1 text-[13px] transition-colors',
                isActive
                  ? 'bg-canvas font-semibold text-foreground'
                  : 'font-medium text-muted-foreground hover:text-foreground',
              )
            }
          >
            {item.label}
          </NavLink>
        ))}
      </nav>

      <div className="relative ml-auto flex items-center gap-2.5" ref={userMenuRef}>
        <button
          type="button"
          onClick={() => setUserMenuOpen((open) => !open)}
          className="hidden items-center gap-2.5 rounded-md px-1 py-1 hover:bg-canvas sm:flex"
          aria-expanded={userMenuOpen}
          aria-haspopup="menu"
        >
          <div className="text-right">
            <p className="text-[12.5px] font-semibold leading-tight text-foreground">
              {displayName}
            </p>
            <p className="text-[10.5px] leading-tight text-muted-foreground">Công dân</p>
          </div>
          <UserAvatar name={displayName} size="sm" />
        </button>
        <button
          type="button"
          onClick={() => setUserMenuOpen((open) => !open)}
          className="rounded-md p-1 hover:bg-canvas sm:hidden"
          aria-expanded={userMenuOpen}
          aria-haspopup="menu"
          aria-label={displayName}
        >
          <UserAvatar name={displayName} size="sm" />
        </button>
        {userMenuOpen && (
          <div
            role="menu"
            className="absolute right-0 top-full z-50 mt-1 min-w-[140px] overflow-hidden rounded-md border border-border bg-card shadow-md"
          >
            <button
              type="button"
              role="menuitem"
              onClick={handleLogout}
              className="flex w-full items-center gap-2 px-3 py-2 text-sm text-muted-foreground hover:bg-canvas hover:text-foreground"
            >
              <LogOut className="h-4 w-4" />
              Đăng xuất
            </button>
          </div>
        )}
        <button
          type="button"
          className="rounded p-1.5 text-muted-foreground hover:bg-canvas md:hidden"
          onClick={() => setMenuOpen((o) => !o)}
          aria-label="Menu"
        >
          {menuOpen ? <X className="h-5 w-5" /> : <Menu className="h-5 w-5" />}
        </button>
      </div>

      {menuOpen && (
        <div className="absolute inset-x-0 top-12 border-b border-border bg-card md:hidden">
          {NAV_ITEMS.map((item) => (
            <NavLink
              key={item.path}
              to={item.path}
              end={item.path === '/'}
              onClick={() => setMenuOpen(false)}
              className={({ isActive }) =>
                cn(
                  'block px-4 py-3 text-sm',
                  isActive ? 'bg-canvas font-semibold' : 'text-muted-foreground',
                )
              }
            >
              {item.label}
            </NavLink>
          ))}
          <button
            type="button"
            className="block w-full border-t border-border px-4 py-3 text-left text-sm text-muted-foreground"
            onClick={handleLogout}
          >
            Đăng xuất
          </button>
        </div>
      )}
    </header>
  );
}
