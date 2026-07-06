import { useEffect, useMemo, useState } from 'react';
import { NavLink, useLocation, useNavigate } from 'react-router-dom';
import {
  FileText,
  Gauge,
  LayoutDashboard,
  LayoutGrid,
  ListChecks,
  LogOut,
  Menu,
  Users,
  X,
} from 'lucide-react';
import {
  AppBar,
  Box,
  Drawer,
  IconButton,
  List,
  ListItemButton,
  ListItemIcon,
  Menu as MuiMenu,
  MenuItem,
  Toolbar,
  Typography,
} from '@mui/material';

import { useAuth } from '@/features/auth/AuthProvider';
import { getStoredUser } from '@/features/auth/authStorage';
import { canResolveRouting } from '@/features/internal/internalCaseAccess';
import { usePendingRoutingRequests } from '@/features/internal/hooks/usePendingRoutingRequests';
import { CrmsLogo } from '@/shared/components/CrmsLogo';
import { UserAvatar } from '@/shared/components/UserAvatar';

type AppRole = 'admin' | 'commander' | 'investigator' | 'duty_officer';

const COPY = {
  admin: 'Quản trị viên',
  commander: 'Chỉ huy',
  investigator: 'Điều tra viên',
  dutyOfficer: 'Cảnh sát trực ban',
  category: 'Danh mục tội phạm',
  criteria: 'Tiêu chí nguy cấp',
  scoring: 'Chấm điểm nguy cấp',
  cases: 'Hàng đợi vụ việc',
  roster: 'Lịch ca trực',
  dashboard: 'Bảng điều hành',
  operationsHeader: 'Điều hành',
  logout: 'Đăng xuất',
  close: 'Đóng',
  openMenu: 'Mở menu',
  subtitle: 'Quản lý Báo cáo',
} as const;

const ROLE_LABEL: Record<AppRole, string> = {
  admin: COPY.admin,
  commander: COPY.commander,
  investigator: COPY.investigator,
  duty_officer: COPY.dutyOfficer,
};

const DRAWER_WIDTH = 216;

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

type NavigationItem = {
  to: string;
  label: string;
  icon: React.ReactNode;
  show?: boolean;
  badge?: number;
  sectionLabel?: string;
};

function SidebarNavigation({
  items,
  pathname,
}: {
  items: NavigationItem[];
  pathname: string;
}) {
  return (
    <List sx={{ px: 1.25, py: 1 }}>
      {items.filter((item) => item.show !== false).map((item) => {
        const active = pathname.startsWith(item.to);
        return (
          <Box key={item.to}>
            {item.sectionLabel ? (
              <Box
                sx={{
                  px: 1,
                  pt: 1.5,
                  pb: 0.5,
                  fontSize: 9,
                  fontWeight: 700,
                  letterSpacing: '0.1em',
                  textTransform: 'uppercase',
                  color: 'rgba(255,255,255,0.3)',
                }}
              >
                {item.sectionLabel}
              </Box>
            ) : null}
          <ListItemButton
            component={NavLink}
            to={item.to}
            selected={active}
            sx={{
              minHeight: 40,
              borderRadius: 2,
              mb: 0.5,
              color: active ? 'primary.contrastText' : 'rgba(255,255,255,0.72)',
              '&.Mui-selected': {
                bgcolor: 'rgba(255,255,255,0.12)',
                color: 'primary.contrastText',
              },
              '&.Mui-selected:hover': {
                bgcolor: 'rgba(255,255,255,0.16)',
              },
              '&:hover': {
                bgcolor: 'rgba(255,255,255,0.06)',
              },
            }}
          >
            <ListItemIcon sx={{ minWidth: 30, color: 'inherit' }}>{item.icon}</ListItemIcon>
            <Box sx={{ flex: 1, fontSize: 12.5, fontWeight: active ? 700 : 600 }}>
              {item.label}
            </Box>
            {item.badge ? (
              <Box
                sx={{
                  borderRadius: 1,
                  bgcolor: 'error.main',
                  color: 'error.contrastText',
                  px: 0.75,
                  py: 0.125,
                  fontSize: 10,
                  fontWeight: 800,
                  lineHeight: 1.5,
                }}
              >
                {item.badge}
              </Box>
            ) : null}
          </ListItemButton>
          </Box>
        );
      })}
    </List>
  );
}

export function InternalSidebar({
  variant = 'internal',
  mobileOpen,
  onMobileClose,
}: InternalSidebarProps) {
  const { user, logout } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const [menuAnchorEl, setMenuAnchorEl] = useState<HTMLElement | null>(null);
  const hasRoutingPermission = variant === 'internal' && canResolveRouting();
  const { items: pendingRouting } = usePendingRoutingRequests(hasRoutingPermission);

  useEffect(() => {
    onMobileClose();
    setMenuAnchorEl(null);
  }, [location.pathname, onMobileClose]);

  const navigation = useMemo(() => {
    if (variant === 'admin') {
      const adminPermissions = getStoredUser()?.permissions ?? [];
      return [
        {
          to: '/admin/categories',
          label: COPY.category,
          icon: <LayoutGrid size={14} />,
        },
        {
          to: '/admin/urgency-criteria',
          label: COPY.criteria,
          icon: <ListChecks size={14} />,
        },
        {
          to: '/admin/urgency-scoring',
          label: COPY.scoring,
          icon: <Gauge size={14} />,
        },
        {
          to: '/internal/cases',
          label: COPY.cases,
          icon: <FileText size={14} />,
          show: adminPermissions.includes('report_case:read'),
          sectionLabel: COPY.operationsHeader,
        },
        {
          to: '/internal/roster',
          label: COPY.roster,
          icon: <Users size={14} />,
          show: adminPermissions.includes('unit_shift:read'),
          sectionLabel: adminPermissions.includes('report_case:read')
            ? undefined
            : COPY.operationsHeader,
        },
        {
          to: '/internal/dashboard',
          label: COPY.dashboard,
          icon: <LayoutDashboard size={14} />,
          show:
            (user?.roles?.includes('ADMIN') ?? false) ||
            (user?.roles?.includes('COMMANDER') ?? false),
          sectionLabel:
            adminPermissions.includes('report_case:read') || adminPermissions.includes('unit_shift:read')
              ? undefined
              : COPY.operationsHeader,
        },
      ] satisfies NavigationItem[];
    }

    const permissions = getStoredUser()?.permissions ?? [];
    const role = deriveRole(user ?? {});
    return [
      {
        to: '/internal/cases',
        label: COPY.cases,
        icon: <FileText size={14} />,
        badge: pendingRouting.length || undefined,
      },
      {
        to: '/internal/roster',
        label: COPY.roster,
        icon: <Users size={14} />,
        show: permissions.includes('unit_shift:read'),
      },
      {
        to: '/internal/dashboard',
        label: COPY.dashboard,
        icon: <LayoutDashboard size={14} />,
        show: role === 'commander' || permissions.includes('report_case:read'),
      },
    ] satisfies NavigationItem[];
  }, [pendingRouting.length, user, variant]);

  if (!user) return null;

  const role = deriveRole(user);
  const displayName = user.fullName ?? user.username;

  function handleLogout() {
    logout();
    navigate('/login');
  }

  const sidebarContent = (
    <Box sx={{ display: 'flex', height: '100%', flexDirection: 'column' }}>
      <Box sx={{ borderBottom: '1px solid rgba(255,255,255,0.08)', px: 2, py: 2 }}>
        <CrmsLogo variant="light" size="md" />
        <Typography sx={{ mt: 0.75, fontSize: 9.5, color: 'rgba(255,255,255,0.35)' }}>
          {COPY.subtitle}
        </Typography>
      </Box>

      <Box sx={{ flex: 1, overflowY: 'auto' }}>
        <SidebarNavigation items={navigation} pathname={location.pathname} />
      </Box>

      <Box sx={{ borderTop: '1px solid rgba(255,255,255,0.08)', px: 2, py: 1.75 }}>
        <Box
          role="button"
          tabIndex={0}
          onClick={(event) => setMenuAnchorEl(event.currentTarget)}
          onKeyDown={(event) => {
            if (event.key === 'Enter' || event.key === ' ') {
              event.preventDefault();
              setMenuAnchorEl(event.currentTarget as HTMLElement);
            }
          }}
          sx={{
            display: 'flex',
            alignItems: 'center',
            gap: 1.25,
            borderRadius: 2,
            px: 0.5,
            py: 0.5,
            cursor: 'pointer',
            '&:hover': {
              bgcolor: 'rgba(255,255,255,0.06)',
            },
          }}
        >
          <UserAvatar name={displayName} size="sm" variant="dark" />
          <Box sx={{ minWidth: 0, flex: 1 }}>
            <Typography noWrap sx={{ fontSize: 12, fontWeight: 700, color: 'primary.contrastText' }}>
              {displayName}
            </Typography>
            <Typography sx={{ fontSize: 10, color: 'rgba(255,255,255,0.38)' }}>
              {ROLE_LABEL[role]}
            </Typography>
          </Box>
        </Box>
      </Box>

      <MuiMenu
        anchorEl={menuAnchorEl}
        open={Boolean(menuAnchorEl)}
        onClose={() => setMenuAnchorEl(null)}
        transformOrigin={{ vertical: 'bottom', horizontal: 'left' }}
        anchorOrigin={{ vertical: 'top', horizontal: 'left' }}
      >
        <MenuItem onClick={handleLogout}>
          <Box sx={{ display: 'flex', alignItems: 'center', gap: 1 }}>
            <LogOut size={14} />
            <span>{COPY.logout}</span>
          </Box>
        </MenuItem>
      </MuiMenu>
    </Box>
  );

  return (
    <Box sx={{ width: { md: DRAWER_WIDTH }, flexShrink: { md: 0 } }}>
      <Drawer
        variant="temporary"
        open={mobileOpen}
        onClose={onMobileClose}
        ModalProps={{ keepMounted: true }}
        sx={{
          display: { xs: 'block', md: 'none' },
          '& .MuiDrawer-paper': {
            width: DRAWER_WIDTH,
            boxSizing: 'border-box',
          },
        }}
      >
        <IconButton
          onClick={onMobileClose}
          aria-label={COPY.close}
          sx={{
            position: 'absolute',
            top: 8,
            right: 8,
            color: 'primary.contrastText',
          }}
        >
          <X size={18} />
        </IconButton>
        {sidebarContent}
      </Drawer>

      <Drawer
        variant="permanent"
        open
        sx={{
          display: { xs: 'none', md: 'block' },
          '& .MuiDrawer-paper': {
            width: DRAWER_WIDTH,
            boxSizing: 'border-box',
          },
        }}
      >
        {sidebarContent}
      </Drawer>
    </Box>
  );
}

export function InternalMobileBar({ onOpen }: { onOpen: () => void }) {
  return (
    <AppBar position="sticky" sx={{ display: { md: 'none' } }}>
      <Toolbar sx={{ minHeight: 48, gap: 1 }}>
        <IconButton edge="start" onClick={onOpen} aria-label={COPY.openMenu} color="inherit">
          <Menu size={18} />
        </IconButton>
        <Typography
          sx={{
            fontFamily: "'JetBrains Mono', ui-monospace, monospace",
            fontSize: 12,
            fontWeight: 700,
            letterSpacing: '0.22em',
            color: 'primary.main',
          }}
        >
          CRMS
        </Typography>
      </Toolbar>
    </AppBar>
  );
}
