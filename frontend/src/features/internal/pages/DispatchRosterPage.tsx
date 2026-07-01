import { useEffect, useMemo, useState } from 'react';
import { Link } from 'react-router-dom';
import { CalendarDays, ChevronLeft, ChevronRight, Users } from 'lucide-react';

import {
  canManageUnitShifts,
  canViewUnitRoster,
  resolveRosterUnitId,
} from '@/features/internal/dutyShiftAccess';
import { getDispatchMatrix } from '@/features/internal/api/dutyShiftApi';
import { useMyDutyShift } from '@/features/internal/hooks/useMyDutyShift';
import { useUnitDutyShifts } from '@/features/internal/hooks/useUnitDutyShifts';
import {
  dutyShiftRoleLabel,
  formatWeekLabel,
  weekRangeFromAnchor,
} from '@/features/internal/dutyShiftUi';
import { formatInternalDate } from '@/features/internal/internalCaseUi';
import { Badge } from '@/components/ui/badge';
import { Button } from '@/components/ui/button';
import {
  Table,
  TableBody,
  TableCell,
  TableHead,
  TableHeader,
  TableRow,
} from '@/components/ui/table';

const COPY = {
  title: 'Lịch ca trực đơn vị',
  subtitle: 'Xem ai đang trực và tải vụ việc trong đơn vị của bạn',
  noPermission: 'Bạn không có quyền xem lịch ca trực đơn vị.',
  noUnit: 'Không xác định được đơn vị. Cần ca trực đang hoạt động hoặc phân công đơn vị trong hồ sơ.',
  loadError: 'Không thể tải lịch ca trực. Vui lòng thử lại.',
  retry: 'Thử lại',
  empty: 'Không có ca trực trong tuần này.',
  activeBadge: 'Đang trực',
  inactiveBadge: 'Ngoài ca',
  colOfficer: 'Cán bộ',
  colRole: 'Vai trò',
  colStart: 'Bắt đầu',
  colEnd: 'Kết thúc',
  colStatus: 'Trạng thái',
  colOpenCases: 'Vụ đang mở',
  weekPrev: 'Tuần trước',
  weekNext: 'Tuần sau',
  onDutyNow: 'Đang trực ngay bây giờ',
  scheduleLink: 'Sắp xếp ca trực',
} as const;

function TableRowSkeleton({ cols }: { cols: number }) {
  return (
    <TableRow>
      {Array.from({ length: cols }, (_, i) => (
        <TableCell key={i}>
          <div className="h-4 animate-pulse rounded bg-border" />
        </TableCell>
      ))}
    </TableRow>
  );
}

export function DispatchRosterPage() {
  const canView = canViewUnitRoster();
  const canManage = canManageUnitShifts();
  const { duty, loading: dutyLoading } = useMyDutyShift();
  const unitId = useMemo(() => resolveRosterUnitId(duty), [duty]);
  const [weekAnchor, setWeekAnchor] = useState(() => new Date());
  const weekRange = useMemo(() => weekRangeFromAnchor(weekAnchor), [weekAnchor]);
  const { shifts, loading, error, refetch } = useUnitDutyShifts(unitId, weekRange);
  const [matrixSummary, setMatrixSummary] = useState<string | null>(null);

  useEffect(() => {
    if (!unitId) {
      setMatrixSummary(null);
      return;
    }
    let cancelled = false;
    void getDispatchMatrix({ unitId })
      .then((matrix) => {
        if (cancelled) return;
        const count = matrix.officers.filter((o) => o.activeNow).length;
        setMatrixSummary(
          count > 0
            ? `${count} cán bộ đang trực tại ${matrix.unitName}`
            : `Không có cán bộ đang trực tại ${matrix.unitName}`,
        );
      })
      .catch(() => {
        if (!cancelled) setMatrixSummary(null);
      });
    return () => {
      cancelled = true;
    };
  }, [unitId]);

  if (!canView) {
    return (
      <div className="mx-auto max-w-[1200px] px-6 py-7">
        <h1 className="text-xl font-semibold text-foreground">{COPY.title}</h1>
        <p className="mt-4 text-sm text-muted-foreground">{COPY.noPermission}</p>
      </div>
    );
  }

  if (!dutyLoading && !unitId) {
    return (
      <div className="mx-auto max-w-[1200px] px-6 py-7">
        <h1 className="text-xl font-semibold text-foreground">{COPY.title}</h1>
        <p className="mt-4 text-sm text-muted-foreground">{COPY.noUnit}</p>
      </div>
    );
  }

  return (
    <div className="mx-auto max-w-[1200px] px-6 py-7">
      <div className="flex flex-wrap items-start justify-between gap-3">
        <div>
          <h1 className="text-xl font-semibold text-foreground">{COPY.title}</h1>
          <p className="mt-1 text-sm text-muted-foreground">{COPY.subtitle}</p>
          {duty?.unitName && (
            <p className="mt-1 text-xs text-muted-foreground">Đơn vị: {duty.unitName}</p>
          )}
        </div>
        {canManage && (
          <Link
            to="/internal/schedule"
            className="inline-flex items-center gap-1.5 rounded-md border border-border bg-card px-3 py-2 text-sm font-medium hover:bg-canvas"
          >
            <CalendarDays className="h-4 w-4" />
            {COPY.scheduleLink}
          </Link>
        )}
      </div>

      {matrixSummary && (
        <div className="mt-4 flex items-center gap-2 rounded-lg border border-emerald-200 bg-emerald-50 px-3 py-2 text-sm text-emerald-900">
          <Users className="h-4 w-4 shrink-0" />
          <span>{COPY.onDutyNow}: {matrixSummary}</span>
        </div>
      )}

      <div className="mt-5 flex flex-wrap items-center justify-between gap-2">
        <p className="text-sm font-medium text-foreground">{formatWeekLabel(weekAnchor)}</p>
        <div className="flex gap-2">
          <Button
            type="button"
            variant="outline"
            size="sm"
            onClick={() => {
              const prev = new Date(weekAnchor);
              prev.setDate(prev.getDate() - 7);
              setWeekAnchor(prev);
            }}
          >
            <ChevronLeft className="h-4 w-4" />
            {COPY.weekPrev}
          </Button>
          <Button
            type="button"
            variant="outline"
            size="sm"
            onClick={() => {
              const next = new Date(weekAnchor);
              next.setDate(next.getDate() + 7);
              setWeekAnchor(next);
            }}
          >
            {COPY.weekNext}
            <ChevronRight className="h-4 w-4" />
          </Button>
        </div>
      </div>

      {error && (
        <div className="mt-4 rounded-lg border border-destructive/30 bg-destructive/5 px-4 py-3 text-sm">
          <p className="text-destructive">{COPY.loadError}</p>
          <Button type="button" variant="outline" size="sm" className="mt-2" onClick={() => void refetch()}>
            {COPY.retry}
          </Button>
        </div>
      )}

      <div className="mt-4 overflow-hidden rounded-lg border border-border bg-card">
        <Table>
          <TableHeader>
            <TableRow>
              <TableHead>{COPY.colOfficer}</TableHead>
              <TableHead>{COPY.colRole}</TableHead>
              <TableHead>{COPY.colStart}</TableHead>
              <TableHead>{COPY.colEnd}</TableHead>
              <TableHead>{COPY.colStatus}</TableHead>
              <TableHead className="text-right">{COPY.colOpenCases}</TableHead>
            </TableRow>
          </TableHeader>
          <TableBody>
            {loading || dutyLoading ? (
              <>
                <TableRowSkeleton cols={6} />
                <TableRowSkeleton cols={6} />
              </>
            ) : shifts.length === 0 ? (
              <TableRow>
                <TableCell colSpan={6} className="py-10 text-center text-sm text-muted-foreground">
                  {COPY.empty}
                </TableCell>
              </TableRow>
            ) : (
              shifts.map((shift) => (
                <TableRow key={shift.id}>
                  <TableCell className="font-medium">{shift.officerDisplayName}</TableCell>
                  <TableCell>{dutyShiftRoleLabel(shift.roleOnDuty)}</TableCell>
                  <TableCell>{formatInternalDate(shift.startsAt)}</TableCell>
                  <TableCell>{formatInternalDate(shift.endsAt)}</TableCell>
                  <TableCell>
                    {shift.activeNow ? (
                      <Badge className="bg-emerald-100 text-emerald-900 hover:bg-emerald-100">
                        {COPY.activeBadge}
                      </Badge>
                    ) : (
                      <Badge variant="secondary">{COPY.inactiveBadge}</Badge>
                    )}
                  </TableCell>
                  <TableCell className="text-right tabular-nums">{shift.openCaseCount}</TableCell>
                </TableRow>
              ))
            )}
          </TableBody>
        </Table>
      </div>
    </div>
  );
}
