import { useEffect, useMemo, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { ChevronRight, FileText, Search, UserCheck } from 'lucide-react';
import { useAuth } from '@/features/auth/AuthProvider';
import { getAccessTokenSubject as getUserIdFromJwt, getJwtJurisdictions, isNationalScopeLevel } from '@/features/auth/jwtUtils';
import {
  listInternalCases,
  listPendingRoutingRequests,
  acceptRoutingRequest,
  rejectRoutingRequest,
  type InternalCaseStatus,
  type InternalCaseSummary,
  type PendingRoutingRequest,
} from '@/features/internal/api/internalCaseApi';
import { listPublicCategories, type PublicCategory } from '@/features/report-case/api/reportCaseApi';
import { listProvinces, listWards, type ProvinceItem, type WardItem } from '@/features/report-case/api/locationApi';
import {
  formatInternalDate,
  formatCaseAssignment,
  internalStatusLabel,
  internalStatusVariant,
  INTERNAL_BADGE_CLASSES,
  urgencyLabel,
} from '@/features/internal/internalCaseUi';

type QueueTab = 'mine' | 'all' | 'pending';

const COPY = {
  title: 'Hàng đợi vụ việc',
  subtitle: 'Vụ việc auto-dispatch trong phạm vi phường trực ban của bạn',
  tabMine: 'Gán cho tôi',
  tabAll: 'Toàn phường',
  tabPending: 'Chờ tiếp nhận',
  searchPlaceholder: 'Tìm theo mã, danh mục hoặc mô tả...',
  loadError: 'Không thể tải hàng đợi vụ việc. Vui lòng thử lại.',
  retry: 'Thử lại',
  emptyMine: 'Chưa có vụ việc nào được gán cho bạn.',
  emptyAll: 'Không có vụ việc trong phạm vi phường.',
  emptyPending: 'Không có yêu cầu chuyển phạm vi đang chờ.',
  routingAccept: 'Tiếp nhận',
  routingReject: 'Từ chối',
  routingFromUnit: 'Từ',
  routingToUnit: 'Sang',
  routingEscalate: 'Chuyển cấp tỉnh',
  routingActionError: 'Không thể xử lý yêu cầu. Thử lại.',
  identityError: 'Không xác định được tài khoản. Vui lòng đăng nhập lại.',
  badgeMine: 'Của tôi',
  badgeUnassigned: 'Chưa phân công',
  officerPrefix: 'Cán bộ:',
  urgencyPrefix: 'Mức độ:',
  happeningNow: 'Đang diễn ra',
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
  { label: internalStatusLabel('NEW'), value: 'NEW' },
  { label: internalStatusLabel('VERIFYING'), value: 'VERIFYING' },
  { label: internalStatusLabel('WAITING_FOR_TRANSFER'), value: 'WAITING_FOR_TRANSFER' },
  { label: internalStatusLabel('TRANSFERRED_TO_INVESTIGATION'), value: 'TRANSFERRED_TO_INVESTIGATION' },
  { label: internalStatusLabel('RESOLVED'), value: 'RESOLVED' },
  { label: internalStatusLabel('SPAM'), value: 'SPAM' },
];

const SELECT_CLASS =
  'w-full rounded-md border border-[#D8DEE6] bg-white px-3 py-2 text-sm focus:outline-none focus:ring-2 focus:ring-[#1E3A5F] focus:border-transparent';

function StatusBadge({ status }: { status: InternalCaseStatus }) {
  const variant = internalStatusVariant(status);
  return (
    <span
      className={`inline-flex items-center rounded px-2 py-0.5 text-xs font-medium ${INTERNAL_BADGE_CLASSES[variant]}`}
    >
      {internalStatusLabel(status)}
    </span>
  );
}

function CardSkeleton() {
  return (
    <div className="rounded-lg border border-[#D8DEE6] bg-white p-4 animate-pulse">
      <div className="h-4 w-32 rounded bg-[#D8DEE6] mb-2" />
      <div className="h-3 w-full rounded bg-[#D8DEE6] mb-1" />
      <div className="h-3 w-2/3 rounded bg-[#D8DEE6]" />
    </div>
  );
}

const PAGE_SIZE = 20;

export function OfficerCasesPage() {
  const navigate = useNavigate();
  const { user } = useAuth();
  const currentUserId = getUserIdFromJwt();
  const jurisdictions = useMemo(() => getJwtJurisdictions(), [user?.username]);

  const scopeLevel = (user?.scopeLevel ?? jurisdictions[0]?.scope_level ?? 'WARD').toUpperCase();
  const showLocationFilters =
    isNationalScopeLevel(scopeLevel) || scopeLevel === 'PROVINCE';

  const [queueTab, setQueueTab] = useState<QueueTab>('mine');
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
    if (queueTab === 'pending') {
      let cancelled = false;
      setLoading(true);
      setError(null);
      listPendingRoutingRequests()
        .then((items) => {
          if (!cancelled) {
            setPendingRouting(items);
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
    }

    if (queueTab === 'mine' && !currentUserId) {
      setCases([]);
      setTotalElements(0);
      setLoading(false);
      setError(COPY.identityError);
      return undefined;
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

  const tabAllLabel =
    scopeLevel === 'PROVINCE'
      ? 'Toàn tỉnh'
      : isNationalScopeLevel(scopeLevel)
        ? 'Toàn quốc'
        : COPY.tabAll;

  const totalPages = Math.max(1, Math.ceil(totalElements / PAGE_SIZE));
  const canGoPrev = page > 0;
  const canGoNext = page + 1 < totalPages;

  return (
    <div className="mx-auto w-full max-w-3xl px-4 py-6 space-y-4">
      <div>
        <h1 className="text-xl font-semibold text-[#1E3A5F]">{COPY.title}</h1>
        <p className="mt-1 text-sm text-muted-foreground">{COPY.subtitle}</p>
      </div>

      <div className="flex gap-2">
        <button
          type="button"
          onClick={() => setQueueTab('mine')}
          className={`flex items-center gap-1.5 rounded-md border px-3 py-2 text-sm font-medium transition-colors ${
            queueTab === 'mine'
              ? 'border-[#1E3A5F] bg-[#1E3A5F] text-white'
              : 'border-[#D8DEE6] bg-white text-gray-700 hover:border-[#1E3A5F]/40'
          }`}
        >
          <UserCheck className="h-4 w-4" />
          {COPY.tabMine}
        </button>
        <button
          type="button"
          onClick={() => setQueueTab('all')}
          className={`rounded-md border px-3 py-2 text-sm font-medium transition-colors ${
            queueTab === 'all'
              ? 'border-[#1E3A5F] bg-[#1E3A5F] text-white'
              : 'border-[#D8DEE6] bg-white text-gray-700 hover:border-[#1E3A5F]/40'
          }`}
        >
          {tabAllLabel}
        </button>
        <button
          type="button"
          onClick={() => setQueueTab('pending')}
          className={`rounded-md border px-3 py-2 text-sm font-medium transition-colors ${
            queueTab === 'pending'
              ? 'border-[#1E3A5F] bg-[#1E3A5F] text-white'
              : 'border-[#D8DEE6] bg-white text-gray-700 hover:border-[#1E3A5F]/40'
          }`}
        >
          {COPY.tabPending}
        </button>
      </div>

      {queueTab !== 'pending' && (
      <div className="grid gap-3 sm:grid-cols-2">
        <label className="block space-y-1">
          <span className="text-xs font-medium text-gray-600">{COPY.filterCategory}</span>
          <select
            value={categoryFilter}
            onChange={(e) => setCategoryFilter(e.target.value)}
            className={SELECT_CLASS}
          >
            <option value="">{COPY.filterAll}</option>
            {categories.map((c) => (
              <option key={c.code} value={c.code}>{c.name}</option>
            ))}
          </select>
        </label>
        <label className="block space-y-1">
          <span className="text-xs font-medium text-gray-600">{COPY.filterStatus}</span>
          <select
            value={statusFilter}
            onChange={(e) => setStatusFilter(e.target.value as InternalCaseStatus | '')}
            className={SELECT_CLASS}
          >
            {STATUS_OPTIONS.map((opt) => (
              <option key={opt.value || 'all'} value={opt.value}>{opt.label}</option>
            ))}
          </select>
        </label>
        {showLocationFilters && (
          <>
            <label className="block space-y-1">
              <span className="text-xs font-medium text-gray-600">{COPY.filterProvince}</span>
              <select
                value={provinceFilter}
                onChange={(e) => {
                  setProvinceFilter(e.target.value);
                  setWardFilter('');
                }}
                className={SELECT_CLASS}
              >
                <option value="">{COPY.filterAll}</option>
                {visibleProvinces.map((p) => (
                  <option key={p.code} value={p.code}>{p.name}</option>
                ))}
              </select>
            </label>
            <label className="block space-y-1">
              <span className="text-xs font-medium text-gray-600">{COPY.filterWard}</span>
              <select
                value={wardFilter}
                onChange={(e) => setWardFilter(e.target.value)}
                disabled={!provinceFilter}
                className={`${SELECT_CLASS} disabled:bg-gray-50 disabled:text-gray-400`}
              >
                <option value="">{COPY.filterAll}</option>
                {wards.map((w) => (
                  <option key={w.code} value={w.code}>{w.name}</option>
                ))}
              </select>
            </label>
          </>
        )}
      </div>
      )}

      {queueTab !== 'pending' && (
      <div className="relative">
        <Search className="absolute left-3 top-3 h-4 w-4 text-gray-400" />
        <input
          type="search"
          value={query}
          onChange={(e) => setQuery(e.target.value)}
          placeholder={COPY.searchPlaceholder}
          className="w-full rounded-md border border-[#D8DEE6] bg-white pl-9 pr-3 py-2.5 text-sm focus:outline-none focus:ring-2 focus:ring-[#1E3A5F] focus:border-transparent"
        />
      </div>
      )}

      {loading ? (
        <div className="space-y-2">
          <CardSkeleton />
          <CardSkeleton />
        </div>
      ) : error ? (
        <div className="rounded-lg border border-red-200 bg-red-50 p-6 text-center">
          <p className="text-sm text-red-600">{error}</p>
          <button
            type="button"
            onClick={() => setRetryKey((k) => k + 1)}
            className="mt-3 text-sm text-red-700 underline"
          >
            {COPY.retry}
          </button>
        </div>
      ) : queueTab === 'pending' ? (
        pendingRouting.length === 0 ? (
        <div className="rounded-lg border border-[#D8DEE6] bg-white p-10 text-center">
          <FileText className="mx-auto mb-3 h-10 w-10 text-gray-300" />
          <p className="text-sm text-gray-500">{COPY.emptyPending}</p>
        </div>
        ) : (
        <div className="space-y-2">
          {pendingRouting.map((item) => (
            <div
              key={item.routingRequestId}
              className="rounded-lg border border-[#D8DEE6] bg-white p-4 space-y-3"
            >
              <div className="flex flex-wrap items-center gap-2">
                <span className="font-mono text-xs font-semibold text-[#1E3A5F]">{item.caseCode}</span>
                <span className="text-xs text-gray-600">
                  {item.routingType === 'ESCALATE'
                    ? `${COPY.routingEscalate}: ${item.fromUnitName} → ${item.toUnitName}`
                    : `${COPY.routingFromUnit} ${item.fromUnitName} → ${COPY.routingToUnit} ${item.toUnitName}`}
                </span>
              </div>
              <p className="text-sm text-gray-700">{item.reason}</p>
              <div className="flex gap-2">
                <button
                  type="button"
                  disabled={routingActionId === item.routingRequestId}
                  className="rounded bg-[#1E3A5F] px-3 py-1.5 text-sm text-white hover:bg-[#152d4a] disabled:opacity-50"
                  onClick={() => {
                    if (routingActionId) return;
                    setRoutingActionId(item.routingRequestId);
                    void acceptRoutingRequest(item.routingRequestId)
                      .then(() => setRetryKey((k) => k + 1))
                      .catch(() => setError(COPY.routingActionError))
                      .finally(() => setRoutingActionId(null));
                  }}
                >
                  {COPY.routingAccept}
                </button>
                <button
                  type="button"
                  disabled={routingActionId === item.routingRequestId}
                  className="rounded border border-gray-300 px-3 py-1.5 text-sm text-gray-700 hover:bg-gray-50 disabled:opacity-50"
                  onClick={() => {
                    if (routingActionId) return;
                    if (!window.confirm('Từ chối yêu cầu chuyển phạm vi?')) return;
                    setRoutingActionId(item.routingRequestId);
                    void rejectRoutingRequest(item.routingRequestId)
                      .then(() => setRetryKey((k) => k + 1))
                      .catch(() => setError(COPY.routingActionError))
                      .finally(() => setRoutingActionId(null));
                  }}
                >
                  {COPY.routingReject}
                </button>
              </div>
            </div>
          ))}
        </div>
        )
      ) : cases.length === 0 ? (
        <div className="rounded-lg border border-[#D8DEE6] bg-white p-10 text-center">
          <FileText className="mx-auto mb-3 h-10 w-10 text-gray-300" />
          <p className="text-sm text-gray-500">
            {queueTab === 'mine' ? COPY.emptyMine : COPY.emptyAll}
          </p>
        </div>
      ) : (
        <div className="space-y-2">
          {cases.map((c) => {
            const assignment = formatCaseAssignment(
              c.assignedOfficerId,
              c.assignedOfficerUsername,
              c.assignedUnitName,
              currentUserId,
            );
            return (
              <div
                key={c.id}
                role="button"
                tabIndex={0}
                onClick={() => navigate(`/internal/cases/${c.id}`)}
                onKeyDown={(e) =>
                  e.key === 'Enter' && navigate(`/internal/cases/${c.id}`)
                }
                className="w-full rounded-lg border border-[#D8DEE6] bg-white p-4 cursor-pointer hover:border-[#1E3A5F]/40 hover:shadow-sm transition-all text-left"
              >
                <div className="flex items-start justify-between gap-3">
                  <div className="flex-1 min-w-0">
                    <div className="flex flex-wrap items-center gap-2 mb-1">
                      <span className="font-mono text-xs font-semibold text-[#1E3A5F]">
                        {c.caseCode}
                      </span>
                      <StatusBadge status={c.status} />
                      {assignment.isMine && (
                        <span className="text-xs font-medium text-[#1B6B3A] bg-[#1B6B3A]/10 px-2 py-0.5 rounded">
                          {COPY.badgeMine}
                        </span>
                      )}
                      {assignment.isUnassigned && (
                        <span className="text-xs text-amber-700 bg-amber-50 px-2 py-0.5 rounded border border-amber-200">
                          {COPY.badgeUnassigned}
                        </span>
                      )}
                    </div>
                    <p className="text-sm text-gray-800 line-clamp-2">{c.descriptionSummary}</p>
                    <div className="mt-2 flex flex-wrap items-center gap-2 text-xs text-gray-500">
                      <span>{c.categoryName}</span>
                      <span>·</span>
                      <span>{COPY.urgencyPrefix} {urgencyLabel(c.urgencyLevel)}</span>
                      <span>·</span>
                      <span>{formatInternalDate(c.reportedAt)}</span>
                      {!assignment.isUnassigned && assignment.officerLabel && (
                        <>
                          <span>·</span>
                          <span>
                            {COPY.officerPrefix}{' '}
                            <span className={assignment.isMine ? 'font-medium text-[#1B6B3A]' : ''}>
                              {assignment.officerLabel}
                            </span>
                          </span>
                        </>
                      )}
                      {assignment.unitLabel && (
                        <>
                          <span>·</span>
                          <span>{assignment.unitLabel}</span>
                        </>
                      )}
                      {c.isHappeningNow && (
                        <>
                          <span>·</span>
                          <span className="text-red-600 font-medium">{COPY.happeningNow}</span>
                        </>
                      )}
                    </div>
                  </div>
                  <ChevronRight className="h-4 w-4 text-gray-400 shrink-0 mt-1" />
                </div>
              </div>
            );
          })}
        </div>
      )}

      {!loading && !error && queueTab !== 'pending' && cases.length > 0 && (
        <div className="flex flex-col items-center gap-2 sm:flex-row sm:justify-between">
          <p className="text-xs text-gray-400">
            Hiển thị {cases.length} / {totalElements} {COPY.showingCases}
            {totalPages > 1 ? ` · Trang ${page + 1}/${totalPages}` : ''}
          </p>
          {totalPages > 1 && (
            <div className="flex gap-2">
              <button
                type="button"
                disabled={!canGoPrev}
                onClick={() => setPage((p) => Math.max(0, p - 1))}
                className="rounded border border-[#D8DEE6] px-3 py-1 text-xs disabled:opacity-40"
              >
                {COPY.pagePrev}
              </button>
              <button
                type="button"
                disabled={!canGoNext}
                onClick={() => setPage((p) => p + 1)}
                className="rounded border border-[#D8DEE6] px-3 py-1 text-xs disabled:opacity-40"
              >
                {COPY.pageNext}
              </button>
            </div>
          )}
        </div>
      )}
    </div>
  );
}
