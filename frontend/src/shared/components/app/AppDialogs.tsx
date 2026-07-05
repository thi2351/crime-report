import type { ReactNode } from 'react';

import {
  Dialog,
  DialogActions,
  DialogContent,
  DialogContentText,
  DialogTitle,
  type DialogProps,
} from '@mui/material';

import { AppButton } from '@/shared/components/app/AppPrimitives';

export type AppDialogProps = {
  open: boolean;
  onClose: () => void;
  title: string;
  description?: string;
  children: ReactNode;
  actions?: ReactNode;
  maxWidth?: DialogProps['maxWidth'];
  fullWidth?: boolean;
};

export function AppDialog({
  open,
  onClose,
  title,
  description,
  children,
  actions,
  maxWidth = 'sm',
  fullWidth = true,
}: AppDialogProps) {
  return (
    <Dialog open={open} onClose={onClose} maxWidth={maxWidth} fullWidth={fullWidth}>
      <DialogTitle>{title}</DialogTitle>
      <DialogContent dividers>
        {description ? <DialogContentText sx={{ mb: 2 }}>{description}</DialogContentText> : null}
        {children}
      </DialogContent>
      {actions ? <DialogActions>{actions}</DialogActions> : null}
    </Dialog>
  );
}

export type AppConfirmDialogProps = {
  open: boolean;
  onClose: () => void;
  onConfirm: () => void;
  title: string;
  description?: string;
  confirmLabel: string;
  cancelLabel?: string;
  confirming?: boolean;
  confirmColor?: 'primary' | 'error';
};

export function AppConfirmDialog({
  open,
  onClose,
  onConfirm,
  title,
  description,
  confirmLabel,
  cancelLabel = 'Hủy',
  confirming = false,
  confirmColor = 'primary',
}: AppConfirmDialogProps) {
  return (
    <Dialog open={open} onClose={onClose} maxWidth="xs" fullWidth>
      <DialogTitle>{title}</DialogTitle>
      {description ? (
        <DialogContent>
          <DialogContentText>{description}</DialogContentText>
        </DialogContent>
      ) : null}
      <DialogActions>
        <AppButton variant="text" onClick={onClose} disabled={confirming}>
          {cancelLabel}
        </AppButton>
        <AppButton
          variant="contained"
          color={confirmColor}
          onClick={onConfirm}
          loading={confirming}
        >
          {confirmLabel}
        </AppButton>
      </DialogActions>
    </Dialog>
  );
}
