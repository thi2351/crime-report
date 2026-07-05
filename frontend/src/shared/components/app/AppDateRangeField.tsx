import { useMemo, useState, type MouseEvent } from 'react';
import { CalendarDays, ChevronDown, X } from 'lucide-react';
import {
  Box,
  IconButton,
  Popover,
  Typography,
} from '@mui/material';

import { AppTextField } from '@/shared/components/app/AppPrimitives';

function formatDateLabel(value: string): string {
  const [year, month, day] = value.split('-');
  if (!year || !month || !day) {
    return value;
  }
  return `${day}/${month}/${year}`;
}

function formatRangeLabel(fromValue: string, toValue: string): string {
  if (!fromValue && !toValue) {
    return 'Chọn khoảng ngày';
  }
  if (fromValue && toValue) {
    return `${formatDateLabel(fromValue)} - ${formatDateLabel(toValue)}`;
  }
  return fromValue ? `Từ ${formatDateLabel(fromValue)}` : `Đến ${formatDateLabel(toValue)}`;
}

export type AppDateRangeFieldProps = {
  fromValue: string;
  toValue: string;
  onFromChange: (value: string) => void;
  onToChange: (value: string) => void;
  fromLabel?: string;
  toLabel?: string;
};

export function AppDateRangeField({
  fromValue,
  toValue,
  onFromChange,
  onToChange,
  fromLabel = 'Từ',
  toLabel = 'Đến',
}: AppDateRangeFieldProps) {
  const [anchorEl, setAnchorEl] = useState<HTMLElement | null>(null);

  const label = useMemo(
    () => formatRangeLabel(fromValue, toValue),
    [fromValue, toValue],
  );

  function openPopover(event: MouseEvent<HTMLElement>) {
    event.stopPropagation();
    setAnchorEl(event.currentTarget);
  }

  function closePopover() {
    setAnchorEl(null);
  }

  return (
    <Box sx={{ display: 'flex', alignItems: 'center', gap: 0.75 }} onClick={(e) => e.stopPropagation()}>
      <Box
        role="button"
        tabIndex={0}
        onClick={openPopover}
        onKeyDown={(event) => {
          if (event.key === 'Enter' || event.key === ' ') {
            event.preventDefault();
            setAnchorEl(event.currentTarget);
          }
        }}
        sx={{
          display: 'flex',
          minHeight: 32,
          flex: 1,
          alignItems: 'center',
          justifyContent: 'space-between',
          gap: 1,
          borderRadius: 2,
          border: '1px solid',
          borderColor: 'divider',
          bgcolor: 'background.paper',
          px: 1.25,
          py: 0.5,
          cursor: 'pointer',
        }}
      >
        <Box sx={{ display: 'flex', minWidth: 0, alignItems: 'center', gap: 1 }}>
          <CalendarDays size={14} />
          <Typography noWrap sx={{ fontSize: 12 }}>
            {label}
          </Typography>
        </Box>
        <ChevronDown size={14} />
      </Box>

      {(fromValue || toValue) && (
        <IconButton
          size="small"
          aria-label="Xóa khoảng ngày"
          onClick={(event) => {
            event.preventDefault();
            event.stopPropagation();
            onFromChange('');
            onToChange('');
          }}
          sx={{
            border: '1px solid',
            borderColor: 'divider',
            borderRadius: 2,
          }}
        >
          <X size={14} />
        </IconButton>
      )}

      <Popover
        open={Boolean(anchorEl)}
        anchorEl={anchorEl}
        onClose={closePopover}
        anchorOrigin={{ vertical: 'bottom', horizontal: 'left' }}
        transformOrigin={{ vertical: 'top', horizontal: 'left' }}
      >
        <Box sx={{ display: 'flex', width: 320, flexDirection: 'column', gap: 2, p: 2 }}>
          <Typography sx={{ fontSize: 11, fontWeight: 700 }}>
            Chọn khoảng ngày
          </Typography>
          <AppTextField
            label={fromLabel}
            type="date"
            value={fromValue}
            onChange={(event) => onFromChange(event.target.value)}
            slotProps={{ inputLabel: { shrink: true } }}
          />
          <AppTextField
            label={toLabel}
            type="date"
            value={toValue}
            onChange={(event) => onToChange(event.target.value)}
            slotProps={{ inputLabel: { shrink: true } }}
          />
        </Box>
      </Popover>
    </Box>
  );
}
