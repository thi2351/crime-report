import type { ReactNode } from 'react';

import {
  Box,
  Card,
  CardContent,
  CardHeader,
  Divider,
  Tab,
  Tabs,
  Typography,
} from '@mui/material';

export type AppPageHeaderProps = {
  title: string;
  subtitle?: string;
  actions?: ReactNode;
};

export function AppPageHeader({ title, subtitle, actions }: AppPageHeaderProps) {
  return (
    <Box
      sx={{
        display: 'flex',
        flexDirection: { xs: 'column', sm: 'row' },
        justifyContent: 'space-between',
        alignItems: { xs: 'flex-start', sm: 'flex-start' },
        gap: 2,
      }}
    >
      <Box>
        <Typography variant="h5" color="text.primary">
          {title}
        </Typography>
        {subtitle ? (
          <Typography color="text.secondary" sx={{ mt: 0.5, fontSize: 13 }}>
            {subtitle}
          </Typography>
        ) : null}
      </Box>
      {actions ? <Box sx={{ flexShrink: 0 }}>{actions}</Box> : null}
    </Box>
  );
}

export type AppSectionCardProps = {
  title?: string;
  description?: string;
  actions?: ReactNode;
  children: ReactNode;
};

export function AppSectionCard({
  title,
  description,
  actions,
  children,
}: AppSectionCardProps) {
  return (
    <Card>
      {title || description || actions ? (
        <>
          <CardHeader
            title={title}
            subheader={description}
            action={actions}
            titleTypographyProps={{ variant: 'h6' }}
            subheaderTypographyProps={{ sx: { fontSize: 13, color: 'text.secondary' } }}
          />
          <Divider />
        </>
      ) : null}
      <CardContent>{children}</CardContent>
    </Card>
  );
}

export function AppEmptyState({
  title,
  description,
  icon,
}: {
  title: string;
  description?: string;
  icon?: ReactNode;
}) {
  return (
    <Box
      sx={{
        display: 'flex',
        minHeight: 180,
        flexDirection: 'column',
        alignItems: 'center',
        justifyContent: 'center',
        gap: 1.5,
        px: 4,
        py: 6,
        textAlign: 'center',
      }}
    >
      {icon ? <Box sx={{ color: 'text.secondary' }}>{icon}</Box> : null}
      <Typography variant="h6">{title}</Typography>
      {description ? <Typography color="text.secondary">{description}</Typography> : null}
    </Box>
  );
}

export function AppLoadingState({ message }: { message?: string }) {
  return (
    <Box
      sx={{
        display: 'flex',
        flexDirection: 'column',
        alignItems: 'center',
        justifyContent: 'center',
        gap: 1.5,
        py: 6,
      }}
    >
      <Typography color="text.secondary">{message ?? 'Đang tải…'}</Typography>
    </Box>
  );
}

export type AppTab = {
  id: string;
  label: string;
  count?: number;
};

export function AppTabs({
  tabs,
  activeId,
  onChange,
  className,
}: {
  tabs: AppTab[];
  activeId: string;
  onChange: (id: string) => void;
  className?: string;
}) {
  return (
    <Box className={className} sx={{ borderBottom: 1, borderColor: 'divider' }}>
      <Tabs
        value={activeId}
        onChange={(_, value) => onChange(value)}
        variant="scrollable"
        allowScrollButtonsMobile
      >
        {tabs.map((tab) => (
          <Tab
            key={tab.id}
            value={tab.id}
            label={
              <Box sx={{ display: 'flex', alignItems: 'center', gap: 1 }}>
                <span>{tab.label}</span>
                {tab.count !== undefined ? (
                  <Box
                    sx={{
                      borderRadius: 1,
                      bgcolor: activeId === tab.id ? 'divider' : 'action.hover',
                      color: activeId === tab.id ? 'text.primary' : 'text.secondary',
                      px: 0.75,
                      py: 0.125,
                      fontSize: 10.5,
                      fontWeight: 700,
                      lineHeight: 1.5,
                    }}
                  >
                    {tab.count}
                  </Box>
                ) : null}
              </Box>
            }
          />
        ))}
      </Tabs>
    </Box>
  );
}

export function AppShell({
  sidebar,
  mobileBar,
  children,
}: {
  sidebar: ReactNode;
  mobileBar?: ReactNode;
  children: ReactNode;
}) {
  return (
    <Box sx={{ display: 'flex', minHeight: '100vh', bgcolor: 'background.default' }}>
      {sidebar}
      <Box sx={{ display: 'flex', minWidth: 0, flex: 1, flexDirection: 'column' }}>
        {mobileBar}
        <Box component="main" sx={{ flex: 1, overflowY: 'auto' }}>
          {children}
        </Box>
      </Box>
    </Box>
  );
}
