import type { ReactNode } from 'react';

import { ArrowDown, ArrowUp, ArrowUpDown } from 'lucide-react';
import {
  Box,
  ButtonBase,
  Paper,
  Skeleton,
  Table,
  TableBody,
  TableCell,
  TableContainer,
  TableHead,
  TableRow,
  Typography,
} from '@mui/material';

import {
  AppButton,
  AppDateRangeField,
  AppSelect,
  AppTextField,
} from '@/shared/components/app';
import { cn } from '@/lib/utils';

export type FilterOption = { value: string; label: string };

export type ColumnFilter =
  | {
      type: 'text';
      value: string;
      onChange: (value: string) => void;
      placeholder?: string;
    }
  | {
      type: 'select';
      value: string;
      onChange: (value: string) => void;
      options: FilterOption[];
      disabled?: boolean;
    }
  | {
      type: 'dateRange';
      fromValue: string;
      toValue: string;
      onFromChange: (value: string) => void;
      onToChange: (value: string) => void;
      fromLabel?: string;
      toLabel?: string;
    };

export type FilterableColumn<T> = {
  id: string;
  label: string;
  minWidth?: string;
  headerClassName?: string;
  cellClassName?: string;
  filter?: ColumnFilter;
  sort?: {
    direction: 'asc' | 'desc' | null;
    onToggle: () => void;
  };
  render: (row: T) => ReactNode;
};

export type FilterableDataTableProps<T> = {
  columns: FilterableColumn<T>[];
  data: T[];
  rowKey: (row: T) => string;
  loading?: boolean;
  refreshing?: boolean;
  error?: string | null;
  onRetry?: () => void;
  retryLabel?: string;
  emptyMessage?: string;
  filteredEmptyMessage?: string;
  hasUnfilteredData?: boolean;
  onRowClick?: (row: T) => void;
  minTableWidth?: string;
  skeletonRowCount?: number;
  className?: string;
};

function SortIcon({ direction }: { direction: 'asc' | 'desc' | null }) {
  if (direction === 'asc') {
    return <ArrowUp size={14} />;
  }
  if (direction === 'desc') {
    return <ArrowDown size={14} />;
  }
  return <ArrowUpDown size={14} />;
}

function ColumnFilterControl({ filter }: { filter: ColumnFilter }) {
  if (filter.type === 'text') {
    return (
      <AppTextField
        value={filter.value}
        onChange={(event) => filter.onChange(event.target.value)}
        placeholder={filter.placeholder}
        variant="outlined"
        autoComplete="off"
        slotProps={{ htmlInput: { spellCheck: false } }}
      />
    );
  }

  if (filter.type === 'select') {
    return (
      <AppSelect
        value={filter.value}
        onChange={filter.onChange}
        options={filter.options}
        disabled={filter.disabled}
        placeholder={filter.options[0]?.label}
      />
    );
  }

  return (
    <AppDateRangeField
      fromValue={filter.fromValue}
      toValue={filter.toValue}
      onFromChange={filter.onFromChange}
      onToChange={filter.onToChange}
      fromLabel={filter.fromLabel}
      toLabel={filter.toLabel}
    />
  );
}

function ColumnHeader({
  label,
  filter,
  sort,
}: {
  label: string;
  filter?: ColumnFilter;
  sort?: FilterableColumn<unknown>['sort'];
}) {
  return (
    <Box sx={{ display: 'flex', flexDirection: 'column', gap: 1 }}>
      {sort ? (
        <ButtonBase
          onClick={(event) => {
            event.stopPropagation();
            sort.onToggle();
          }}
          sx={{
            justifyContent: 'flex-start',
            gap: 0.75,
            borderRadius: 1,
            py: 0.25,
          }}
        >
          <Typography sx={{ fontSize: 12, fontWeight: 700, lineHeight: 1.3 }}>
            {label}
          </Typography>
          <Box sx={{ color: sort.direction ? 'text.primary' : 'text.secondary', display: 'flex' }}>
            <SortIcon direction={sort.direction} />
          </Box>
        </ButtonBase>
      ) : (
        <Typography sx={{ fontSize: 12, fontWeight: 700, lineHeight: 1.3 }}>
          {label}
        </Typography>
      )}
      {filter ? <ColumnFilterControl filter={filter} /> : null}
    </Box>
  );
}

function TableRowSkeleton({ cols }: { cols: number }) {
  return (
    <TableRow>
      {Array.from({ length: cols }).map((_, index) => (
        <TableCell key={index} sx={{ px: 2, py: 1.5 }}>
          <Skeleton variant="rounded" height={18} />
        </TableCell>
      ))}
    </TableRow>
  );
}

export function FilterableTableSkeleton({
  cols,
  rows = 2,
  className,
}: {
  cols: number;
  rows?: number;
  className?: string;
}) {
  return (
    <TableContainer component={Paper} className={className} sx={{ borderRadius: 3 }}>
      <Table>
        <TableBody>
          {Array.from({ length: rows }).map((_, index) => (
            <TableRowSkeleton key={index} cols={cols} />
          ))}
        </TableBody>
      </Table>
    </TableContainer>
  );
}

export function AppFilterableTable<T>({
  columns,
  data,
  rowKey,
  loading = false,
  refreshing = false,
  error = null,
  onRetry,
  retryLabel = 'Thử lại',
  emptyMessage = 'Không có dữ liệu.',
  filteredEmptyMessage = 'Không có dữ liệu phù hợp bộ lọc trên trang này.',
  hasUnfilteredData = false,
  onRowClick,
  minTableWidth = 'min-w-[1480px]',
  skeletonRowCount = 3,
  className,
}: FilterableDataTableProps<T>) {
  const colCount = columns.length;

  return (
    <Box className={className}>
      {error && !loading && onRetry && hasUnfilteredData ? (
        <Paper
          variant="outlined"
          sx={{
            mb: 2,
            borderColor: 'error.main',
            bgcolor: 'color-mix(in srgb, hsl(var(--destructive)) 6%, white)',
            px: 2,
            py: 1.5,
          }}
        >
          <Box
            sx={{
              display: 'flex',
              flexDirection: { xs: 'column', sm: 'row' },
              gap: 1,
              justifyContent: 'space-between',
              alignItems: { xs: 'flex-start', sm: 'center' },
            }}
          >
            <Typography color="error.main" sx={{ fontSize: 14 }}>
              {error}
            </Typography>
            <AppButton variant="text" color="error" onClick={onRetry}>
              {retryLabel}
            </AppButton>
          </Box>
        </Paper>
      ) : null}

      <TableContainer component={Paper} sx={{ position: 'relative', borderRadius: 3 }}>
        {refreshing ? (
          <Box
            aria-hidden
            sx={{
              position: 'absolute',
              inset: 0,
              zIndex: 1,
              bgcolor: 'rgba(255,255,255,0.42)',
            }}
          />
        ) : null}

        <Table className={cn(minTableWidth)}>
          <TableHead>
            <TableRow hover={false}>
              {columns.map((column) => (
                <TableCell
                  key={column.id}
                  className={cn(column.minWidth, column.headerClassName)}
                  sx={{ px: 2, py: 1.5, verticalAlign: 'bottom' }}
                >
                  <ColumnHeader label={column.label} filter={column.filter} sort={column.sort} />
                </TableCell>
              ))}
            </TableRow>
          </TableHead>

          <TableBody sx={refreshing ? { opacity: 0.6 } : undefined}>
            {loading ? (
              Array.from({ length: skeletonRowCount }).map((_, index) => (
                <TableRowSkeleton key={index} cols={colCount} />
              ))
            ) : error && data.length === 0 && !hasUnfilteredData ? (
              <TableRow hover={false}>
                <TableCell colSpan={colCount} sx={{ py: 8, textAlign: 'center', color: 'error.main' }}>
                  {error}
                </TableCell>
              </TableRow>
            ) : data.length === 0 ? (
              <TableRow hover={false}>
                <TableCell colSpan={colCount} sx={{ py: 8, textAlign: 'center', color: 'text.secondary' }}>
                  {hasUnfilteredData ? filteredEmptyMessage : emptyMessage}
                </TableCell>
              </TableRow>
            ) : (
              data.map((row) => (
                <TableRow
                  key={rowKey(row)}
                  hover={Boolean(onRowClick)}
                  onClick={onRowClick ? () => onRowClick(row) : undefined}
                  sx={{
                    cursor: onRowClick ? 'pointer' : 'default',
                    '&:last-of-type td': {
                      borderBottom: 'none',
                    },
                  }}
                >
                  {columns.map((column) => (
                    <TableCell
                      key={column.id}
                      className={column.cellClassName}
                      sx={{ px: 2, py: 1.5, verticalAlign: 'top' }}
                    >
                      {column.render(row)}
                    </TableCell>
                  ))}
                </TableRow>
              ))
            )}
          </TableBody>
        </Table>
      </TableContainer>
    </Box>
  );
}

export const FilterableDataTable = AppFilterableTable;

/** Converts local date inputs (YYYY-MM-DD) to ISO instants for API reportedFrom/reportedTo. */
export function dateRangeToIso(
  fromDate: string,
  toDate: string,
): { from: string | null; to: string | null } {
  const from = dayStartIso(fromDate);
  const to = dayEndIso(toDate);
  if (from && to && from > to) {
    return { from: null, to: null };
  }
  return { from, to };
}

function dayStartIso(dateValue: string): string | null {
  if (!dateValue) return null;
  const [year, month, day] = dateValue.split('-').map(Number);
  if (!year || !month || !day) return null;
  return new Date(year, month - 1, day, 0, 0, 0, 0).toISOString();
}

function dayEndIso(dateValue: string): string | null {
  if (!dateValue) return null;
  const [year, month, day] = dateValue.split('-').map(Number);
  if (!year || !month || !day) return null;
  return new Date(year, month - 1, day, 23, 59, 59, 999).toISOString();
}
