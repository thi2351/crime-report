import type { ReactNode } from 'react';

import {
  Alert,
  Avatar,
  Box,
  Button,
  Checkbox,
  Chip,
  CircularProgress,
  FormControl,
  FormControlLabel,
  FormHelperText,
  InputAdornment,
  InputLabel,
  MenuItem,
  Select,
  TextField,
  Typography,
  type AlertColor,
  type ButtonProps,
  type CheckboxProps,
  type ChipProps,
  type SelectProps,
  type TextFieldProps,
} from '@mui/material';

export type AppSelectOption = {
  value: string;
  label: ReactNode;
  disabled?: boolean;
};

export type AppButtonProps = ButtonProps & {
  loading?: boolean;
};

export function AppButton({
  children,
  loading = false,
  disabled,
  startIcon,
  ...props
}: AppButtonProps) {
  return (
    <Button
      disabled={disabled || loading}
      startIcon={loading ? <CircularProgress color="inherit" size={14} /> : startIcon}
      {...props}
    >
      {children}
    </Button>
  );
}

export function AppTextField(props: TextFieldProps) {
  return <TextField fullWidth size="small" {...props} />;
}

export function AppTextarea(props: TextFieldProps) {
  return <TextField fullWidth size="small" multiline minRows={3} {...props} />;
}

type AppSelectProps = Omit<SelectProps<string>, 'value' | 'onChange'> & {
  value: string;
  onChange: (value: string) => void;
  label?: string;
  helperText?: ReactNode;
  errorText?: ReactNode;
  options: AppSelectOption[];
  placeholder?: string;
};

export function AppSelect({
  value,
  onChange,
  label,
  helperText,
  errorText,
  options,
  placeholder,
  displayEmpty = Boolean(placeholder),
  fullWidth = true,
  size = 'small',
  ...props
}: AppSelectProps) {
  const labelId = props.id ? `${props.id}-label` : undefined;
  // With displayEmpty the box always renders content (placeholder or the
  // selected label), so the label must stay shrunk or it overlaps that text.
  const shrinkLabel = displayEmpty ? true : undefined;

  return (
    <FormControl fullWidth={fullWidth} error={Boolean(errorText)} size={size}>
      {label ? (
        <InputLabel id={labelId} shrink={shrinkLabel}>
          {label}
        </InputLabel>
      ) : null}
      <Select
        labelId={labelId}
        value={value}
        label={label}
        notched={shrinkLabel}
        displayEmpty={displayEmpty}
        onChange={(event) => onChange(event.target.value)}
        renderValue={(selected) => {
          if (!selected && placeholder) {
            return <Typography color="text.secondary">{placeholder}</Typography>;
          }
          return options.find((option) => option.value === selected)?.label ?? selected;
        }}
        {...props}
      >
        {placeholder && !options.some((option) => option.value === '') ? (
          <MenuItem value="">{placeholder}</MenuItem>
        ) : null}
        {options.map((option) => (
          <MenuItem key={option.value || '__empty__'} value={option.value} disabled={option.disabled}>
            {option.label}
          </MenuItem>
        ))}
      </Select>
      {errorText ? <FormHelperText>{errorText}</FormHelperText> : null}
      {!errorText && helperText ? <FormHelperText>{helperText}</FormHelperText> : null}
    </FormControl>
  );
}

type AppCheckboxProps = Omit<CheckboxProps, 'onChange'> & {
  label: ReactNode;
  helperText?: ReactNode;
  onChange?: (checked: boolean) => void;
};

export function AppCheckbox({
  label,
  helperText,
  checked,
  onChange,
  ...props
}: AppCheckboxProps) {
  return (
    <Box>
      <FormControlLabel
        control={
          <Checkbox
            checked={checked}
            onChange={(event) => onChange?.(event.target.checked)}
            {...props}
          />
        }
        label={label}
      />
      {helperText ? (
        <Typography color="text.secondary" sx={{ display: 'block', fontSize: 12, ml: 4.5 }}>
          {helperText}
        </Typography>
      ) : null}
    </Box>
  );
}

export function AppChip(props: ChipProps) {
  return <Chip size="small" {...props} />;
}

export function AppAlert({
  severity = 'info',
  children,
}: {
  severity?: AlertColor;
  children: ReactNode;
}) {
  return <Alert severity={severity}>{children}</Alert>;
}

export type AppStatusBadgeProps = {
  label: string;
  color?: string;
  backgroundColor?: string;
};

export function AppStatusBadge({
  label,
  color,
  backgroundColor,
}: AppStatusBadgeProps) {
  return (
    <Chip
      label={label}
      size="small"
      sx={{
        color,
        backgroundColor,
        borderRadius: 1.5,
        fontWeight: 700,
        height: 22,
        '& .MuiChip-label': {
          px: 1.25,
        },
      }}
    />
  );
}

export type AppUserAvatarProps = {
  name: string;
  size?: 'sm' | 'md';
  variant?: 'dark' | 'primary';
};

function initials(name: string): string {
  const parts = name.trim().split(/\s+/);
  if (parts.length === 0) return '?';
  if (parts.length === 1) return parts[0].charAt(0).toUpperCase();
  return (parts[0].charAt(0) + parts[parts.length - 1].charAt(0)).toUpperCase();
}

export function AppUserAvatar({
  name,
  size = 'md',
  variant = 'primary',
}: AppUserAvatarProps) {
  return (
    <Avatar
      sx={{
        width: size === 'sm' ? 28 : 32,
        height: size === 'sm' ? 28 : 32,
        bgcolor: variant === 'dark' ? 'rgba(255,255,255,0.12)' : 'primary.main',
        color: variant === 'dark' ? 'primary.contrastText' : 'primary.contrastText',
      }}
    >
      {initials(name)}
    </Avatar>
  );
}

export function AppSearchField({
  icon,
  ...props
}: TextFieldProps & { icon?: ReactNode }) {
  return (
    <AppTextField
      {...props}
      slotProps={{
        ...props.slotProps,
        input: {
          ...(props.slotProps?.input ?? {}),
          startAdornment: icon ? (
            <InputAdornment position="start">{icon}</InputAdornment>
          ) : undefined,
        },
      }}
    />
  );
}
