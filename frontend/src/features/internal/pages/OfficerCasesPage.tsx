import { useEffect, useMemo, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { FileText, Search } from 'lucide-react';

import { useAuth } from '@/features/auth/AuthProvider';
import { getAccessTokenSubject as getUserIdFromJwt,
  getJwtJurisdictions,
  isNationalScopeLevel,
} from '@/features/auth/jwtUtils';
import {
  listInternalCases,
  acceptRoutingRequest,
  rejectRoutingRequest,
  type InternalCaseStatus,
  type InternalCaseSummary,
  type PendingRoutingRequest,
} from '@/features/internal/api/internalCaseApi';
import { canResolveRouting } from '@/features/internal/internalCaseAccess';
import { DutyShiftChip } from '@/features/internal/components/DutyShiftChip';
import { useMyDutyShift } from '@/features/internal/hooks/useMyDutyShift';
import { usePendingRoutingRequests } from '@/features/internal/hooks/usePendingRoutingRequests';
import { listPublicCategories, type PublicCategory } from '@/features/report-case/api/reportCaseApi';
import {
  formatInternalDate,
  formatCaseAssignment,
  internalStatusLabel,
  internalStatusTinted,
  routingTypeLabel,
  urgencyDotColor,
} from '@/features/internal/internalCaseUi';
import { CaseCode } from '@/shared/components/CaseCode';
import { StatusDot } from '@/shared/components/StatusDot';
import { UnderlineTabs } from '@/shared/components/UnderlineTabs';
import {
  Table,
  TableBody,
  TableCell,
  TableHead,
  TableHeader,
  TableRow,
} from '@/components/ui/table';
import {
  AlertDialog,
  AlertDialogAction,
  AlertDialogCancel,
  AlertDialogContent,
  AlertDialogDescription,
  AlertDialogFooter,
  AlertDialogHeader,
  AlertDialogTitle,
} from '@/components/ui/alert-dialog';
import { Button } from '@/components/ui/button';
import { Badge } from '@/components/ui/badge';
import { Input } from '@/components/ui/input';
import { Label } from '@/components/ui/label';
import { Textarea } from '@/components/ui/textarea';

type QueueTab = 'unit' | 'mine' | 'all' | 'pending';

const COPY = {
  title: 'Hàng đợi vụ việc',
  subtitle: 'Hàng đợi và vụ việc thuộc đơn vị — nhận vụ việc khi trực ban',
  tabUnit: 'Hàng đợi đơn vị',
  tabMine: 'Gán cho tôi',
  tabAll: 'Toàn phường',
  tabPending: 'Chờ tiếp nhận',
  searchPlaceholder: 'Tìm theo mã, danh mục hoặc mô tả...',
  loadError: 'Không thể tải hàng đợi vụ việc. Vui lòng thử lại.',
  retry: 'Thử lại',
  emptyMine: 'Chưa có vụ việc nào được gán cho bạn.',
  emptyUnit: 'Không có vụ việc chờ nhận trong đơn vị.',
  emptyUnitInvestigation: 'Không có vụ việc chờ nhận điều tra trong đơn vị.',
  emptyAll: 'Không có vụ việc trong phạm vi phường.',
  emptyPending: 'Không có yêu cầu chuyển phạm vi đang chờ.',
  routingAccept: 'Tiếp nhận',
  routingReject: 'Từ chối',
  routingRejectTitle: 'Từ chối yêu cầu chuyển phạm vi',
  routingRejectDescription: 'Nhập lý do từ chối để ghi nhận trong hệ thống.',
  routingRejectReasonRequired: 'Lý do từ chối là bắt buộc.',
  routingFromUnit: 'Từ',
  routingActionError: 'Không thể xử lý yêu cầu. Thử lại.',
  identityError: 'Không xác định được tài khoản. Vui lòng đăng nhập lại.',
  badgeMine: 'Của tôi',
  badgeUnassigned: 'Chưa phân công',
  happeningNow: 'Vừa xảy ra',
  hasWeapon: 'Vũ khí',
  showingCases: 'vụ việc',
  pagePrev: 'Trang trước',
  pageNext: 'Trang sau',
  filterCategory: 'Loại tội phạm',
  filterStatus: 'Trạng thái xử lý',
  filterProvince: 'Tỉnh / Thành phố',
  filterWard: 'Phường / Xã',
  filterAll: 'Tất cả',
} as const;

const STATUS_FILTER_VALUES: Array<InternalCaseStatus | ''> = [
  '',
  'NEW',
  'VERIFYING',
  'WAITING_FOR_TRANSFER',
  'TRANSFERRED_TO_INVESTIGATION',
  'RESOLVED',
  'SPAM',
];

const HEADER_SELECT_CLASS =
  'h-7 w-full min-w-0 rounded border border-input bg-card px-1.5 text-[11px] text-foreground focus:outline-none focus:ring-1 focus:ring-ring';

const PAGE_SIZE = 20;

type FilterHeaderProps = {
  label: string;
  value: string;
  onChange: (value: string) => void;
  options: Array<{ value: string; label: string }>;
  disabled?: boolean;
};

function FilterHeader({ label, value, onChange, options, disabled }: FilterHeaderProps) {
  return (
    <div className="space-y-0.5">
      <span className="block text-[10px] font-normal text-muted-foreground">{label}</span>
      <select
        value={value}
        onChange={(e) => onChange(e.target.value)}
        disabled={disabled}
        className={`${HEADER_SELECT_CLASS} disabled:opacity-50`}
        onClick={(e) => e.stopPropagation()}
      >
        {options.map((opt) => (
          <option key={opt.value || 'all'} value={opt.value}>
            {opt.label}
          </option>
        ))}
      </select>
    </div>
  );
}

function TableRowSkeleton({ cols }: { cols: number }) {
  return (
    <TableRow>
      {Array.from({ length: cols }).map((_, i) => (
        <TableCell key={i}>
          <div className="h-4 animate-pulse rounded bg-border" />
        </TableCell>
      ))}
    </TableRow>
  );
}

export function OfficerCasesPage() {
  const navigate = useNavigate();
  const { user } = useAuth();
  const currentUserId = getUserIdFromJwt();
  const jurisdictions = useMemo(() => getJwtJurisdictions(), [user?.username]);

  const scopeLevel = (user?.scopeLevel ?? jurisdictions[0]?.scope_level ?? 'WARD').toUpperCase();
  const hasRoutingPermission = canResolveRouting();
  const isInvestigator = user?.roles?.includes('INVESTIGATOR') ?? false;
  const { duty, loading: dutyLoading } = useMyDutyShift();

  const [queueTab, setQueueTab] = useState<QueueTab | null>(null);
  const [page, setPage] = useState(0);
  const [statusFilter, setStatusFilter] = useState<InternalCaseStatus | ''>('');
  const [categoryFilter, setCategoryFilter] = useState('');
  const [categories, setCategories] = useState<PublicCategory[]>([]);
  const [cases, setCases] = useState<InternalCaseSummary[]>([]);
  const [totalElements, setTotalElements] = useState(0);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [routingActionId, setRoutingActionId] = useState<string | null>(null);
  const [rejectTarget, setRejectTarget] = useState<PendingRoutingRequest | null>(null);
  const [rejectReason, setRejectReason] = useState('');
  const [query, setQuery] = useState('');
  const [debouncedQuery, setDebouncedQuery] = useState('');
  const [retryKey, setRetryKey] = useState(0);
  const { items: pendingRouting, loading: pendingLoading } = usePendingRoutingRequests(
    hasRoutingPermission,
    retryKey,
  );

  const tabAllLabel =
    scopeLevel === 'PROVINCE'
      ? 'Toàn tỉnh'
      : isNationalScopeLevel(scopeLevel)
        ? 'Toàn quốc'
        : COPY.tabAll;

  const tabs = useMemo(() => {
    const items: Array<{ id: QueueTab; label: string; count?: number }> = [
      { id: 'unit', label: COPY.tabUnit, count: queueTab === 'unit' ? totalElements : undefined },
      { id: 'mine', label: COPY.tabMine, count: queueTab === 'mine' ? totalElements : undefined },
      { id: 'all', label: tabAllLabel },
    ];
    if (hasRoutingPermission) {
      items.push({
        id: 'pending',
        label: COPY.tabPending,
        count: pendingRouting.length,
      });
    }
    return items;
  }, [tabAllLabel, hasRoutingPermission, queueTab, totalElements, pendingRouting.length]);

  useEffect(() => {
    if (dutyLoading) return;
    setQueueTab(duty?.onDuty ? 'unit' : 'mine');
  }, [duty, dutyLoading]);

  useEffect(() => {
    listPublicCategories().then(setCategories).catch(() => setCategories([]));
  }, []);

  useEffect(() => {
    const timer = window.setTimeout(() => setDebouncedQuery(query), 300);
    return () => window.clearTimeout(timer);
  }, [query]);

  useEffect(() => {
    setPage(0);
  }, [queueTab, statusFilter, categoryFilter, debouncedQuery]);

  useEffect(() => {
    function onFocus() {
      setRetryKey((k) => k + 1);
    }
    window.addEventListener('focus', onFocus);
    return () => window.removeEventListener('focus', onFocus);
  }, []);

  useEffect(() => {
    if (queueTab === null) return;

    if (queueTab === 'pending') {
      return;
    }

    if (queueTab === 'mine' && !currentUserId) {
      setCases([]);
      setTotalElements(0);
      setLoading(false);
      setError(COPY.identityError);
      return;
    }

    let cancelled = false;
    setLoading(true);
    setError(null);
    listInternalCases({
      page,
      size: PAGE_SIZE,
      status: statusFilter || null,
      categoryCode: categoryFilter || null,
      assignedToMe: queueTab === 'mine',
      unitQueue: queueTab === 'unit',
      queuePhase: queueTab === 'unit' && isInvestigator ? 'INVESTIGATION' : undefined,
      search: debouncedQuery.trim() || null,
    })
      .then((result) => {
        if (!cancelled) {
          setCases(result.content);
          setTotalElements(result.totalElements);
          setLoading(false);
        }
      })
      .catch(() => {
        if (!cancelled) {
          setCases([]);
          setTotalElements(0);
          setError(COPY.loadError);
          setLoading(false);
        }
      });
    return () => {
      cancelled = true;
    };
  }, [
    queueTab,
    page,
    statusFilter,
    categoryFilter,
    debouncedQuery,
    currentUserId,
    retryKey,
    isInvestigator,
  ]);

  const totalPages = Math.max(1, Math.ceil(totalElements / PAGE_SIZE));

  async function handleRejectConfirm() {
    if (!rejectTarget) return;
    if (!rejectReason.trim()) {
      setError(COPY.routingRejectReasonRequired);
      return;
    }
    setRoutingActionId(rejectTarget.routingRequestId);
    try {
      await rejectRoutingRequest(rejectTarget.routingRequestId, rejectReason.trim());
      setRejectTarget(null);
      setRejectReason('');
      setRetryKey((k) => k + 1);
    } catch {
      setError(COPY.routingActionError);
    } finally {
      setRoutingActionId(null);
    }
  }

  const categoryOptions = useMemo(
    () => [
      { value: '', label: COPY.filterAll },
      ...categories.map((c) => ({ value: c.code, label: c.name })),
    ],
    [categories],
  );

  const statusOptions = useMemo(
    () => [
      { value: '', label: COPY.filterAll },
      ...STATUS_FILTER_VALUES.filter((v): v is InternalCaseStatus => v !== '').map((v) => ({
        value: v,
        label: internalStatusLabel(v),
      })),
    ],
    [],
  );

  const tableColCount = 7;

  if (queueTab === null || dutyLoading) {
    return (
      <div className="mx-auto w-full max-w-[1200px] px-6 py-7 pb-20">
        <div className="mb-5">
          <h1 className="mb-0.5 text-xl font-bold text-foreground">{COPY.title}</h1>
          <p className="text-[12.5px] text-muted-foreground">{COPY.subtitle}</p>
        </div>
        <div className="overflow-hidden rounded-lg border border-border bg-card">
          <Table>
            <TableBody>
              <TableRowSkeleton cols={8} />
              <TableRowSkeleton cols={8} />
            </TableBody>
          </Table>
        </div>
      </div>
    );
  }

  return (
    <div className="mx-auto w-full max-w-[1200px] px-6 py-7 pb-20">
      <div className="mb-5 flex flex-wrap items-start justify-between gap-3">
        <div>
          <h1 className="mb-0.5 text-xl font-bold text-foreground">{COPY.title}</h1>
          <p className="text-[12.5px] text-muted-foreground">{COPY.subtitle}</p>
        </div>
        <DutyShiftChip duty={duty} loading={dutyLoading} />
      </div>

      <UnderlineTabs
        tabs={tabs}
        activeId={queueTab}
        onChange={(id) => setQueueTab(id as QueueTab)}
        className="mb-4"
      />

      {queueTab !== 'pending' && (
        <div className="relative mb-4">
          <Search className="pointer-events-none absolute left-3 top-1/2 h-3.5 w-3.5 -translate-y-1/2 text-muted-foreground" />
          <Input
            type="search"
            value={query}
            onChange={(e) => setQuery(e.target.value)}
            placeholder={COPY.searchPlaceholder}
            className="h-9 bg-card pl-9"
          />
        </div>
      )}

      {(queueTab === 'pending' ? pendingLoading : loading) ? (
        <div className="overflow-hidden rounded-lg border border-border bg-card">
          <Table>
            <TableBody>
              <TableRowSkeleton cols={queueTab === 'pending' ? 4 : tableColCount} />
              <TableRowSkeleton cols={queueTab === 'pending' ? 4 : tableColCount} />
            </TableBody>
          </Table>
        </div>
      ) : error ? (
        <div className="rounded-lg border border-destructive/30 bg-destructive/5 p-6 text-center">
          <p className="text-sm text-destructive">{error}</p>
          <button
            type="button"
            onClick={() => setRetryKey((k) => k + 1)}
            className="mt-3 text-sm text-destructive underline"
          >
            {COPY.retry}
          </button>
        </div>
      ) : queueTab === 'pending' ? (
        pendingRouting.length === 0 ? (
          <div className="rounded-lg border border-border bg-card p-10 text-center">
            <FileText className="mx-auto mb-3 h-10 w-10 text-muted-foreground/40" />
            <p className="text-sm text-muted-foreground">{COPY.emptyPending}</p>
          </div>
        ) : (
          <div className="overflow-hidden rounded-lg border border-border bg-card">
            <Table>
              <TableHeader>
                <TableRow className="hover:bg-transparent">
                  <TableHead className="w-[140px]">Mã vụ việc</TableHead>
                  <TableHead>Chuyển giao</TableHead>
                  <TableHead className="min-w-[200px]">Lý do</TableHead>
                  <TableHead className="w-[160px] text-right">Thao tác</TableHead>
                </TableRow>
              </TableHeader>
              <TableBody>
                {pendingRouting.map((item) => (
                  <TableRow key={item.routingRequestId}>
                    <TableCell>
                      <CaseCode>{item.caseCode}</CaseCode>
                    </TableCell>
                    <TableCell className="max-w-[280px] text-xs text-muted-foreground">
                      <div className="flex flex-col gap-1">
                        <Badge variant="secondary" className="w-fit text-[10px] font-medium">
                          {routingTypeLabel(item.routingType)}
                        </Badge>
                        <span className="truncate">
                          {item.fromUnitName} → {item.toUnitName}
                        </span>
                      </div>
                    </TableCell>
                    <TableCell className="max-w-[320px] truncate text-xs text-foreground/80">
                      {item.reason}
                    </TableCell>
                    <TableCell className="text-right">
                      <div className="flex justify-end gap-1.5">
                        <Button
                          size="sm"
                          className="h-7 text-xs"
                          disabled={routingActionId === item.routingRequestId}
                          onClick={() => {
                            setRoutingActionId(item.routingRequestId);
                            void acceptRoutingRequest(item.routingRequestId)
                              .then(() => setRetryKey((k) => k + 1))
                              .catch(() => setError(COPY.routingActionError))
                              .finally(() => setRoutingActionId(null));
                          }}
                        >
                          {COPY.routingAccept}
                        </Button>
                        <Button
                          size="sm"
                          variant="outline"
                          className="h-7 text-xs"
                          disabled={routingActionId === item.routingRequestId}
                          onClick={() => {
                            setRejectTarget(item);
                            setRejectReason('');
                          }}
                        >
                          {COPY.routingReject}
                        </Button>
                      </div>
                    </TableCell>
                  </TableRow>
                ))}
              </TableBody>
            </Table>
          </div>
        )
      ) : (
        <div className="overflow-hidden rounded-lg border border-border bg-card">
          <Table>
            <TableHeader>
              <TableRow className="hover:bg-transparent">
                <TableHead className="w-8 px-3" aria-label="Mức khẩn" />
                <TableHead className="w-[130px]">Mã</TableHead>
                <TableHead className="min-w-[130px]">
                  <FilterHeader
                    label={COPY.filterStatus}
                    value={statusFilter}
                    onChange={(v) => setStatusFilter(v as InternalCaseStatus | '')}
                    options={statusOptions}
                  />
                </TableHead>
                <TableHead className="min-w-[140px]">
                  <FilterHeader
                    label={COPY.filterCategory}
                    value={categoryFilter}
                    onChange={setCategoryFilter}
                    options={categoryOptions}
                  />
                </TableHead>
                <TableHead className="w-[120px]">Tiếp nhận</TableHead>
                <TableHead className="w-[110px]">Phân công</TableHead>
                <TableHead className="min-w-[220px]">Ghi chú</TableHead>
              </TableRow>
            </TableHeader>
            <TableBody>
              {cases.length === 0 ? (
                <TableRow className="hover:bg-transparent">
                  <TableCell colSpan={tableColCount} className="py-10 text-center text-sm text-muted-foreground">
                    {queueTab === 'mine'
                      ? COPY.emptyMine
                      : queueTab === 'unit'
                        ? isInvestigator
                          ? COPY.emptyUnitInvestigation
                          : COPY.emptyUnit
                        : COPY.emptyAll}
                  </TableCell>
                </TableRow>
              ) : (
                cases.map((c) => {
                  const assignment = formatCaseAssignment(
                    c.primaryOfficerId,
                    c.primaryOfficerUsername,
                    c.handlingUnitName,
                    currentUserId,
                  );
                  const statusBadge = internalStatusTinted(c.status);
                  return (
                    <TableRow
                      key={c.id}
                      className="cursor-pointer align-top"
                      onClick={() => navigate(`/internal/cases/${c.id}`)}
                    >
                      <TableCell className="px-3 align-top">
                        <StatusDot color={urgencyDotColor(c.urgencyLevel)} />
                      </TableCell>
                      <TableCell className="align-top">
                        <CaseCode>{c.caseCode}</CaseCode>
                      </TableCell>
                      <TableCell className="align-top">
                        <span
                          className="inline-block rounded px-1.5 py-0.5 text-[10px] font-medium"
                          style={{ color: statusBadge.color, backgroundColor: statusBadge.bg }}
                        >
                          {statusBadge.label}
                        </span>
                      </TableCell>
                      <TableCell className="max-w-[180px] truncate text-xs font-medium align-top">
                        {c.categoryName}
                      </TableCell>
                      <TableCell className="whitespace-nowrap text-xs text-muted-foreground align-top">
                        {formatInternalDate(c.reportedAt)}
                      </TableCell>
                      <TableCell className="max-w-[110px] truncate text-xs text-muted-foreground align-top">
                        {assignment.officerLabel ??
                          (assignment.isUnassigned ? c.handlingUnitName ?? '—' : '—')}
                      </TableCell>
                      <TableCell className="min-w-[220px] whitespace-normal align-top">
                        <div className="flex flex-wrap gap-1 py-0.5">
                          {c.isHappeningNow && (
                            <span className="rounded bg-destructive/10 px-1.5 py-0.5 text-[10px] font-medium leading-snug text-destructive">
                              {COPY.happeningNow}
                            </span>
                          )}
                          {c.hasWeapon && (
                            <span className="rounded bg-warning/10 px-1.5 py-0.5 text-[10px] font-medium leading-snug text-warning">
                              {COPY.hasWeapon}
                            </span>
                          )}
                          {assignment.isMine && (
                            <span className="rounded bg-primary/10 px-1.5 py-0.5 text-[10px] font-medium leading-snug text-primary">
                              {COPY.badgeMine}
                            </span>
                          )}
                        </div>
                      </TableCell>
                    </TableRow>
                  );
                })
              )}
            </TableBody>
          </Table>
        </div>
      )}

      {!loading && !error && queueTab !== 'pending' && cases.length > 0 && (
        <p className="mt-3.5 text-center text-[11.5px] text-muted-foreground/80">
          Hiển thị {cases.length} / {totalElements} {COPY.showingCases}
          {totalPages > 1 ? ` · Trang ${page + 1}/${totalPages}` : ''}
        </p>
      )}

      {!loading && !error && queueTab !== 'pending' && totalPages > 1 && (
        <div className="mt-2 flex justify-center gap-2">
          <Button
            size="sm"
            variant="outline"
            disabled={page <= 0}
            onClick={() => setPage((p) => Math.max(0, p - 1))}
          >
            {COPY.pagePrev}
          </Button>
          <Button
            size="sm"
            variant="outline"
            disabled={page + 1 >= totalPages}
            onClick={() => setPage((p) => p + 1)}
          >
            {COPY.pageNext}
          </Button>
        </div>
      )}

      <AlertDialog
        open={rejectTarget !== null}
        onOpenChange={(open) => {
          if (!open) {
            setRejectTarget(null);
            setRejectReason('');
          }
        }}
      >
        <AlertDialogContent>
          <AlertDialogHeader>
            <AlertDialogTitle>{COPY.routingRejectTitle}</AlertDialogTitle>
            <AlertDialogDescription>{COPY.routingRejectDescription}</AlertDialogDescription>
          </AlertDialogHeader>
          <div className="space-y-2">
            <Label htmlFor="reject-reason">Lý do</Label>
            <Textarea
              id="reject-reason"
              value={rejectReason}
              onChange={(e) => setRejectReason(e.target.value)}
              rows={3}
              className="bg-input-background"
            />
          </div>
          <AlertDialogFooter>
            <AlertDialogCancel>Hủy</AlertDialogCancel>
            <AlertDialogAction onClick={() => void handleRejectConfirm()}>
              {COPY.routingReject}
            </AlertDialogAction>
          </AlertDialogFooter>
        </AlertDialogContent>
      </AlertDialog>
    </div>
  );
}
