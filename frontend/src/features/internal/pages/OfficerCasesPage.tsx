import { useEffect, useMemo, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { ChevronRight, FileText, Search } from 'lucide-react';

import { useAuth } from '@/features/auth/AuthProvider';
import {
  getAccessTokenSubject as getUserIdFromJwt,
  getJwtJurisdictions,
  isNationalScopeLevel,
} from '@/features/auth/jwtUtils';
import { getStoredUser } from '@/features/auth/authStorage';
import {
  listInternalCases,
  listPendingRoutingRequests,
  acceptRoutingRequest,
  rejectRoutingRequest,
  getMyDutyShift,
  type InternalCaseStatus,
  type InternalCaseSummary,
  type PendingRoutingRequest,
} from '@/features/internal/api/internalCaseApi';
import { listPublicCategories, type PublicCategory } from '@/features/report-case/api/reportCaseApi';
import { listProvinces, listWards, type ProvinceItem, type WardItem } from '@/features/report-case/api/locationApi';
import {
  formatInternalDate,
  formatCaseAssignment,
  internalStatusTinted,
  TintedStatusBadge,
  urgencyDotColor,
} from '@/features/internal/internalCaseUi';
import { CaseCode } from '@/shared/components/CaseCode';
import { FlagChip } from '@/shared/components/FlagChip';
import { StatusDot } from '@/shared/components/StatusDot';
import { UnderlineTabs } from '@/shared/components/UnderlineTabs';
import { UnifiedList, UnifiedListRow } from '@/shared/components/UnifiedList';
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
  emptyAll: 'Không có vụ việc trong phạm vi phường.',
  emptyPending: 'Không có yêu cầu chuyển phạm vi đang chờ.',
  routingAccept: 'Tiếp nhận',
  routingReject: 'Từ chối',
  routingRejectTitle: 'Từ chối yêu cầu chuyển phạm vi',
  routingRejectDescription: 'Nhập lý do từ chối để ghi nhận trong hệ thống.',
  routingRejectReasonRequired: 'Lý do từ chối là bắt buộc.',
  routingFromUnit: 'Từ',
  routingToUnit: 'Sang',
  routingEscalate: 'Chuyển cấp tỉnh',
  routingActionError: 'Không thể xử lý yêu cầu. Thử lại.',
  identityError: 'Không xác định được tài khoản. Vui lòng đăng nhập lại.',
  badgeMine: 'Của tôi',
  badgeUnassigned: 'Chưa phân công',
  happeningNow: 'Đang xảy ra',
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

const STATUS_OPTIONS: Array<{ label: string; value: InternalCaseStatus | '' }> = [
  { label: COPY.filterAll, value: '' },
  { label: 'Mới', value: 'NEW' },
  { label: 'Đang xác minh', value: 'VERIFYING' },
  { label: 'Chờ chuyển phạm vi', value: 'WAITING_FOR_TRANSFER' },
  { label: 'Chuyển điều tra', value: 'TRANSFERRED_TO_INVESTIGATION' },
  { label: 'Đã xử lý', value: 'RESOLVED' },
  { label: 'Spam', value: 'SPAM' },
];

const SELECT_CLASS =
  'h-9 w-full rounded-md border border-input bg-card px-3 text-[12.5px] text-foreground focus:outline-none focus:ring-2 focus:ring-ring';

const PAGE_SIZE = 20;

function CardSkeleton() {
  return (
    <div className="animate-pulse border-b border-row-divider px-4 py-4">
      <div className="mb-2 h-4 w-32 rounded bg-border" />
      <div className="h-3 w-full rounded bg-border" />
    </div>
  );
}

export function OfficerCasesPage() {
  const navigate = useNavigate();
  const { user } = useAuth();
  const currentUserId = getUserIdFromJwt();
  const jurisdictions = useMemo(() => getJwtJurisdictions(), [user?.username]);

  const scopeLevel = (user?.scopeLevel ?? jurisdictions[0]?.scope_level ?? 'WARD').toUpperCase();
  const canResolveRouting = getStoredUser()?.permissions?.includes('report_case:reroute') ?? false;
  const showLocationFilters = isNationalScopeLevel(scopeLevel) || scopeLevel === 'PROVINCE';

  const [queueTab, setQueueTab] = useState<QueueTab | null>(null);
  const [page, setPage] = useState(0);
  const [statusFilter, setStatusFilter] = useState<InternalCaseStatus | ''>('');
  const [categoryFilter, setCategoryFilter] = useState('');
  const [provinceFilter, setProvinceFilter] = useState('');
  const [wardFilter, setWardFilter] = useState('');
  const [categories, setCategories] = useState<PublicCategory[]>([]);
  const [provinces, setProvinces] = useState<ProvinceItem[]>([]);
  const [wards, setWards] = useState<WardItem[]>([]);
  const [cases, setCases] = useState<InternalCaseSummary[]>([]);
  const [pendingRouting, setPendingRouting] = useState<PendingRoutingRequest[]>([]);
  const [totalElements, setTotalElements] = useState(0);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [routingActionId, setRoutingActionId] = useState<string | null>(null);
  const [rejectTarget, setRejectTarget] = useState<PendingRoutingRequest | null>(null);
  const [rejectReason, setRejectReason] = useState('');
  const [query, setQuery] = useState('');
  const [debouncedQuery, setDebouncedQuery] = useState('');
  const [retryKey, setRetryKey] = useState(0);

  const allowedProvinceCodes = useMemo(() => {
    if (isNationalScopeLevel(scopeLevel)) return null;
    const codes = jurisdictions
      .map((j) => j.province_code)
      .filter((code): code is string => Boolean(code));
    return [...new Set(codes)];
  }, [jurisdictions, scopeLevel]);

  const visibleProvinces = useMemo(() => {
    if (!allowedProvinceCodes) return provinces;
    return provinces.filter((p) => allowedProvinceCodes.includes(p.code));
  }, [provinces, allowedProvinceCodes]);

  const selectedProvince = visibleProvinces.find((p) => p.code === provinceFilter) ?? null;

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
    if (canResolveRouting) {
      items.push({
        id: 'pending',
        label: COPY.tabPending,
        count: pendingRouting.length,
      });
    }
    return items;
  }, [tabAllLabel, canResolveRouting, queueTab, totalElements, pendingRouting.length]);

  useEffect(() => {
    getMyDutyShift()
      .then((shift) => setQueueTab(shift.onDuty ? 'unit' : 'mine'))
      .catch(() => setQueueTab('mine'));
  }, []);

  useEffect(() => {
    listPublicCategories().then(setCategories).catch(() => setCategories([]));
  }, []);

  useEffect(() => {
    if (!showLocationFilters) return;
    listProvinces().then(setProvinces).catch(() => setProvinces([]));
  }, [showLocationFilters]);

  useEffect(() => {
    if (!selectedProvince) {
      setWards([]);
      return;
    }
    listWards(selectedProvince.id).then(setWards).catch(() => setWards([]));
  }, [selectedProvince]);

  useEffect(() => {
    const timer = window.setTimeout(() => setDebouncedQuery(query), 300);
    return () => window.clearTimeout(timer);
  }, [query]);

  useEffect(() => {
    setPage(0);
  }, [queueTab, statusFilter, categoryFilter, provinceFilter, wardFilter, debouncedQuery]);

  useEffect(() => {
    function onFocus() {
      setRetryKey((k) => k + 1);
    }
    window.addEventListener('focus', onFocus);
    return () => window.removeEventListener('focus', onFocus);
  }, []);

  useEffect(() => {
    if (canResolveRouting) {
      listPendingRoutingRequests()
        .then(setPendingRouting)
        .catch(() => setPendingRouting([]));
    }
  }, [canResolveRouting, retryKey]);

  useEffect(() => {
    if (queueTab === null) return;

    if (queueTab === 'pending') {
      setLoading(true);
      setError(null);
      listPendingRoutingRequests()
        .then((items) => {
          setPendingRouting(items);
          setLoading(false);
        })
        .catch(() => {
          setError(COPY.loadError);
          setLoading(false);
        });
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
      provinceCode: showLocationFilters && provinceFilter ? provinceFilter : null,
      wardCode: showLocationFilters && wardFilter ? wardFilter : null,
      assignedToMe: queueTab === 'mine',
      unitQueue: queueTab === 'unit',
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
    provinceFilter,
    wardFilter,
    showLocationFilters,
    debouncedQuery,
    currentUserId,
    retryKey,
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

  if (queueTab === null) {
    return (
      <div className="mx-auto w-full max-w-[820px] px-6 py-7 pb-20">
        <div className="mb-5">
          <h1 className="mb-0.5 text-xl font-bold text-foreground">{COPY.title}</h1>
          <p className="text-[12.5px] text-muted-foreground">{COPY.subtitle}</p>
        </div>
        <UnifiedList>
          <CardSkeleton />
          <CardSkeleton />
        </UnifiedList>
      </div>
    );
  }

  return (
    <div className="mx-auto w-full max-w-[820px] px-6 py-7 pb-20">
      <div className="mb-5">
        <h1 className="mb-0.5 text-xl font-bold text-foreground">{COPY.title}</h1>
        <p className="text-[12.5px] text-muted-foreground">{COPY.subtitle}</p>
      </div>

      <UnderlineTabs
        tabs={tabs}
        activeId={queueTab}
        onChange={(id) => setQueueTab(id as QueueTab)}
        className="mb-4"
      />

      {queueTab !== 'pending' && (
        <>
          <div className="mb-2 grid grid-cols-1 gap-2 sm:grid-cols-2">
            <select
              value={categoryFilter}
              onChange={(e) => setCategoryFilter(e.target.value)}
              className={SELECT_CLASS}
              aria-label={COPY.filterCategory}
            >
              <option value="">{COPY.filterAll} loại tội</option>
              {categories.map((c) => (
                <option key={c.code} value={c.code}>
                  {c.name}
                </option>
              ))}
            </select>
            <select
              value={statusFilter}
              onChange={(e) => setStatusFilter(e.target.value as InternalCaseStatus | '')}
              className={SELECT_CLASS}
              aria-label={COPY.filterStatus}
            >
              {STATUS_OPTIONS.map((opt) => (
                <option key={opt.value || 'all'} value={opt.value}>
                  {opt.label}
                </option>
              ))}
            </select>
            {showLocationFilters && (
              <>
                <select
                  value={provinceFilter}
                  onChange={(e) => {
                    setProvinceFilter(e.target.value);
                    setWardFilter('');
                  }}
                  className={SELECT_CLASS}
                  aria-label={COPY.filterProvince}
                >
                  <option value="">{COPY.filterAll}</option>
                  {visibleProvinces.map((p) => (
                    <option key={p.code} value={p.code}>
                      {p.name}
                    </option>
                  ))}
                </select>
                <select
                  value={wardFilter}
                  onChange={(e) => setWardFilter(e.target.value)}
                  disabled={!provinceFilter}
                  className={`${SELECT_CLASS} disabled:opacity-50`}
                  aria-label={COPY.filterWard}
                >
                  <option value="">{COPY.filterAll}</option>
                  {wards.map((w) => (
                    <option key={w.code} value={w.code}>
                      {w.name}
                    </option>
                  ))}
                </select>
              </>
            )}
          </div>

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
        </>
      )}

      {loading ? (
        <UnifiedList>
          <CardSkeleton />
          <CardSkeleton />
        </UnifiedList>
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
          <UnifiedList>
            {pendingRouting.map((item, i) => (
              <UnifiedListRow key={item.routingRequestId} isLast={i === pendingRouting.length - 1}>
                <div className="min-w-0 flex-1 space-y-2">
                  <div className="flex flex-wrap items-center gap-2">
                    <CaseCode>{item.caseCode}</CaseCode>
                    <span className="text-xs text-muted-foreground">
                      {item.routingType === 'ESCALATE'
                        ? `${COPY.routingEscalate}: ${item.fromUnitName} → ${item.toUnitName}`
                        : `${COPY.routingFromUnit} ${item.fromUnitName} → ${COPY.routingToUnit} ${item.toUnitName}`}
                    </span>
                  </div>
                  <p className="text-sm text-foreground/80">{item.reason}</p>
                  <div className="flex gap-2">
                    <Button
                      size="sm"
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
                      disabled={routingActionId === item.routingRequestId}
                      onClick={() => {
                        setRejectTarget(item);
                        setRejectReason('');
                      }}
                    >
                      {COPY.routingReject}
                    </Button>
                  </div>
                </div>
              </UnifiedListRow>
            ))}
          </UnifiedList>
        )
      ) : cases.length === 0 ? (
        <div className="rounded-lg border border-border bg-card p-10 text-center">
          <FileText className="mx-auto mb-3 h-10 w-10 text-muted-foreground/40" />
          <p className="text-sm text-muted-foreground">
            {queueTab === 'mine'
              ? COPY.emptyMine
              : queueTab === 'unit'
                ? COPY.emptyUnit
                : COPY.emptyAll}
          </p>
        </div>
      ) : (
        <UnifiedList>
          {cases.map((c, i) => {
            const assignment = formatCaseAssignment(
              c.primaryOfficerId,
              c.primaryOfficerUsername,
              c.handlingUnitName,
              currentUserId,
            );
            const location =
              [c.wardCode, c.provinceCode].filter(Boolean).join(', ') || '—';
            return (
              <UnifiedListRow
                key={c.id}
                onClick={() => navigate(`/internal/cases/${c.id}`)}
                isLast={i === cases.length - 1}
              >
                <StatusDot color={urgencyDotColor(c.urgencyLevel)} className="mt-1" />
                <div className="min-w-0 flex-1">
                  <div className="mb-1 flex flex-wrap items-center gap-1.5">
                    <CaseCode>{c.caseCode}</CaseCode>
                    <TintedStatusBadge badge={internalStatusTinted(c.status)} />
                    {c.isHappeningNow && (
                      <FlagChip variant="danger" dot>
                        {COPY.happeningNow}
                      </FlagChip>
                    )}
                    {assignment.isMine && <FlagChip>{COPY.badgeMine}</FlagChip>}
                    {assignment.isUnassigned && (
                      <FlagChip variant="accent">{COPY.badgeUnassigned}</FlagChip>
                    )}
                    {c.hasWeapon && <FlagChip variant="warning">{COPY.hasWeapon}</FlagChip>}
                  </div>
                  <p className="mb-0.5 text-[13.5px] font-semibold text-foreground">
                    {c.categoryName}
                  </p>
                  <p className="truncate text-[12.5px] text-muted-foreground">
                    {c.descriptionSummary}
                  </p>
                  <div className="mt-1.5 flex flex-wrap items-center gap-2 text-[11px] text-muted-foreground/80">
                    <span>{location}</span>
                    <span>·</span>
                    <span>{formatInternalDate(c.reportedAt)}</span>
                    {assignment.officerLabel && (
                      <>
                        <span>·</span>
                        <span>{assignment.officerLabel}</span>
                      </>
                    )}
                    {c.handlingUnitName && assignment.isUnassigned && (
                      <>
                        <span>·</span>
                        <span>{c.handlingUnitName}</span>
                      </>
                    )}
                  </div>
                </div>
                <ChevronRight className="mt-0.5 h-3.5 w-3.5 shrink-0 text-input" />
              </UnifiedListRow>
            );
          })}
        </UnifiedList>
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
