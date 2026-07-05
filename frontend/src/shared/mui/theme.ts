import { createTheme } from '@mui/material/styles';

const appThemeTokens = {
  background: 'hsl(var(--background))',
  foreground: 'hsl(var(--foreground))',
  card: 'hsl(var(--card))',
  cardForeground: 'hsl(var(--card-foreground))',
  primary: 'hsl(var(--primary))',
  primaryForeground: 'hsl(var(--primary-foreground))',
  secondary: 'hsl(var(--secondary))',
  secondaryForeground: 'hsl(var(--secondary-foreground))',
  muted: 'hsl(var(--muted))',
  mutedForeground: 'hsl(var(--muted-foreground))',
  accent: 'hsl(var(--accent))',
  accentForeground: 'hsl(var(--accent-foreground))',
  success: 'hsl(var(--success))',
  successForeground: 'hsl(var(--success-foreground))',
  warning: 'hsl(var(--warning))',
  warningForeground: 'hsl(var(--warning-foreground))',
  destructive: 'hsl(var(--destructive))',
  destructiveForeground: 'hsl(var(--destructive-foreground))',
  border: 'hsl(var(--border))',
  input: 'hsl(var(--input))',
  inputBackground: 'hsl(var(--input-background))',
  ring: 'hsl(var(--ring))',
  canvas: 'hsl(var(--canvas))',
  inkSecondary: 'hsl(var(--ink-secondary))',
  rowHover: 'hsl(var(--row-hover))',
  rowDivider: 'hsl(var(--row-divider))',
};

export const appTheme = createTheme({
  palette: {
    mode: 'light',
    primary: {
      main: appThemeTokens.primary,
      contrastText: appThemeTokens.primaryForeground,
    },
    secondary: {
      main: appThemeTokens.accent,
      contrastText: appThemeTokens.accentForeground,
    },
    success: {
      main: appThemeTokens.success,
      contrastText: appThemeTokens.successForeground,
    },
    warning: {
      main: appThemeTokens.warning,
      contrastText: appThemeTokens.warningForeground,
    },
    error: {
      main: appThemeTokens.destructive,
      contrastText: appThemeTokens.destructiveForeground,
    },
    background: {
      default: appThemeTokens.canvas,
      paper: appThemeTokens.card,
    },
    text: {
      primary: appThemeTokens.foreground,
      secondary: appThemeTokens.mutedForeground,
    },
    divider: appThemeTokens.border,
  },
  shape: {
    borderRadius: 5,
  },
  typography: {
    fontFamily: "'Be Vietnam Pro', system-ui, sans-serif",
    button: {
      fontWeight: 600,
      textTransform: 'none',
      letterSpacing: 0,
    },
    h4: {
      fontSize: '1.5rem',
      fontWeight: 700,
    },
    h5: {
      fontSize: '1.25rem',
      fontWeight: 700,
    },
    h6: {
      fontSize: '1rem',
      fontWeight: 700,
    },
    subtitle1: {
      fontSize: '0.875rem',
      lineHeight: 1.5,
    },
    body2: {
      lineHeight: 1.55,
    },
    caption: {
      lineHeight: 1.45,
    },
  },
  components: {
    MuiCssBaseline: {
      styleOverrides: {
        body: {
          backgroundColor: appThemeTokens.canvas,
          color: appThemeTokens.foreground,
        },
      },
    },
    MuiPaper: {
      styleOverrides: {
        root: {
          backgroundImage: 'none',
        },
        rounded: {
          borderRadius: 12,
        },
      },
    },
    MuiCard: {
      styleOverrides: {
        root: {
          borderRadius: 14,
          border: `1px solid ${appThemeTokens.border}`,
          boxShadow: 'none',
        },
      },
    },
    MuiButton: {
      defaultProps: {
        disableElevation: true,
        size: 'small',
      },
      styleOverrides: {
        root: {
          minHeight: 34,
          borderRadius: 8,
          paddingInline: 14,
        },
      },
    },
    MuiOutlinedInput: {
      styleOverrides: {
        root: {
          backgroundColor: appThemeTokens.card,
          borderRadius: 8,
          '& .MuiOutlinedInput-notchedOutline': {
            borderColor: appThemeTokens.input,
          },
          '&:hover .MuiOutlinedInput-notchedOutline': {
            borderColor: appThemeTokens.border,
          },
          '&.Mui-focused .MuiOutlinedInput-notchedOutline': {
            borderColor: appThemeTokens.primary,
            boxShadow: `0 0 0 2px color-mix(in srgb, ${appThemeTokens.primary} 14%, transparent)`,
          },
        },
        input: {
          fontSize: '0.875rem',
        },
      },
    },
    MuiFormLabel: {
      styleOverrides: {
        root: {
          fontSize: '0.75rem',
          fontWeight: 600,
          color: appThemeTokens.mutedForeground,
        },
      },
    },
    MuiInputLabel: {
      styleOverrides: {
        root: {
          color: appThemeTokens.mutedForeground,
        },
      },
    },
    MuiTableCell: {
      styleOverrides: {
        head: {
          borderBottom: `1px solid ${appThemeTokens.border}`,
          fontSize: '0.75rem',
          fontWeight: 700,
          color: appThemeTokens.foreground,
          verticalAlign: 'bottom',
        },
        body: {
          borderBottom: `1px solid ${appThemeTokens.rowDivider}`,
          fontSize: '0.875rem',
        },
      },
    },
    MuiTabs: {
      styleOverrides: {
        indicator: {
          backgroundColor: appThemeTokens.foreground,
          height: 2,
        },
      },
    },
    MuiTab: {
      styleOverrides: {
        root: {
          minHeight: 40,
          minWidth: 0,
          paddingInline: 14,
          paddingBlock: 8,
          fontSize: '0.8125rem',
          fontWeight: 600,
          textTransform: 'none',
        },
      },
    },
    MuiDrawer: {
      styleOverrides: {
        paper: {
          backgroundColor: appThemeTokens.primary,
          color: appThemeTokens.primaryForeground,
          borderRight: 'none',
        },
      },
    },
    MuiAppBar: {
      styleOverrides: {
        root: {
          backgroundColor: appThemeTokens.card,
          color: appThemeTokens.foreground,
          boxShadow: 'none',
          borderBottom: `1px solid ${appThemeTokens.border}`,
        },
      },
    },
    MuiAlert: {
      styleOverrides: {
        root: {
          borderRadius: 10,
        },
      },
    },
    MuiChip: {
      styleOverrides: {
        root: {
          borderRadius: 8,
          fontWeight: 600,
        },
        sizeSmall: {
          height: 22,
          fontSize: '0.6875rem',
        },
      },
    },
    MuiAvatar: {
      styleOverrides: {
        root: {
          fontWeight: 700,
          fontSize: '0.75rem',
        },
      },
    },
  },
});

export { appThemeTokens };
