import type { PropsWithChildren } from 'react';

import { CssBaseline, StyledEngineProvider, ThemeProvider } from '@mui/material';

import { appTheme } from '@/shared/mui/theme';

export function AppMuiProvider({ children }: PropsWithChildren) {
  return (
    <StyledEngineProvider injectFirst>
      <ThemeProvider theme={appTheme}>
        <CssBaseline enableColorScheme />
        {children}
      </ThemeProvider>
    </StyledEngineProvider>
  );
}
