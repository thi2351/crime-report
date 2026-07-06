import { useEffect, useMemo, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { FileText } from 'lucide-react';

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
import { useLiveNotifications } from '@/features/internal/hooks/useLiveNotifications';
import { listPublicCategories, type PublicCategory } from '@/features/report-case/api/reportCaseApi';
import { listProvinces, listWards, type ProvinceItem, type WardItem } from '@/features/report-case/api/locationApi';
import { getStoredUser } from '@/features/auth/authStorage';
import {
  formatInternalDate,
  formatCaseAssignment,
  internalStatusLabel,
  internalStatusTinted,
  routingTypeLabel,
  urgencyLabel,
  urgencyTinted,
  TintedStatusBadge,
} from '@/features/internal/internalCaseUi';
import { CaseCode } from '@/shared/components/CaseCode';
import { UnderlineTabs } from '@/shared/components/UnderlineTabs';
import {
  dateRangeToIso,
  FilterableDataTable,
  FilterableTableSkeleton,
  type FilterableColumn,
} from '@/shared/components/FilterableDataTable';
import {
  AppAlert,
  AppButton,
  AppChip,
  AppDialog,
  AppEmptyState,
  AppPageHeader,
  AppSelect,
  AppTextarea,
} from '@/shared/components/app';

type QueueTab = 'unit' | 'mine' | 'all' | 'pending';

const COPY = {
  title: 'Hàng đợi vụ việc',
  subtitle: 'Hàng đợi và vụ việc thuộc đơn vị — nhận vụ việc khi trực ban',
  subtitleAdmin: 'Tra cứu và lọc vụ việc theo địa bàn toàn quốc',
  subtitleCommander: 'Tra cứu vụ việc trong phạm vi địa bàn của bạn',
  tabUnit: 'Hàng đợi đơn vị',
  tabMine: 'Gán cho tôi',
  tabAll: 'Toàn phường',
  tabJurisdiction: 'Toàn địa bàn',
  tabPending: 'Chờ tiếp nhận',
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
  filterUrgency: 'Mức độ khẩn cấp',
  filterCaseCode: 'Mã',
  filterReportedAt: 'Thời gian tiếp nhận',
  filterReportedFrom: 'Từ',
  filterReportedTo: 'Đến',
  filterPrimaryOfficer: 'Người phụ trách chính',
  filterNotes: 'Ghi chú',
  filterProvince: 'Tỉnh / Thành phố',
  filterWard: 'Phường / Xã',
  filterAll: 'Tất cả',
  filterAllProvinces: 'Tất cả tỉnh / TP',
  filterAllWards: 'Tất cả phường / xã',
  filterCaseCodePlaceholder: 'Lọc mã…',
  filterOfficerPlaceholder: 'Lọc tên…',
  notesHappeningNow: 'Vừa xảy ra',
  notesWeapon: 'Có vũ khí',
  notesMine: 'Của tôi',
  notesUnassigned: 'Chưa phân công',
  emptyFiltered: 'Không có vụ việc phù hợp bộ lọc trên trang này.',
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

const URGENCY_FILTER_VALUES = ['', 'CRITICAL', 'HIGH', 'MEDIUM', 'LOW'] as const;

type NotesFilter = '' | 'happeningNow' | 'weapon' | 'mine' | 'unassigned';
type CaseSortKey = 'caseCode' | 'urgency' | 'status' | 'category' | 'reportedAt' | 'primaryOfficer';
type SortDirection = 'asc' | 'desc';

const PAGE_SIZE = 20;

function deriveIsAdminFromStorage(): boolean {
  const u = getStoredUser();
  return (u?.roles?.includes('ADMIN') ?? false) || (u?.permissions?.includes('crime_category:manage') ?? false);
}
const URGENCY_SORT_ORDER: Record<string, number> = {
  CRITICAL: 4,
  HIGH: 3,
  MEDIUM: 2,
  LOW: 1,
};
const STATUS_SORT_ORDER: Record<InternalCaseStatus, number> = {
  NEW: 1,
  VERIFYING: 2,
  WAITING_FOR_TRANSFER: 3,
  TRANSFERRED_TO_INVESTIGATION: 4,
  RESOLVED: 5,
  SPAM: 6,
};

function compareCases(
  left: InternalCaseSummary,
  right: InternalCaseSummary,
  sortKey: CaseSortKey,
  currentUserId: string | null,
): number {
  switch (sortKey) {
    case 'caseCode':
      return compareText(left.caseCode, right.caseCode);
    case 'urgency':
      return compareNumber(
        URGENCY_SORT_ORDER[left.urgencyLevel?.toUpperCase() ?? ''] ?? 0,
        URGENCY_SORT_ORDER[right.urgencyLevel?.toUpperCase() ?? ''] ?? 0,
      ) || compareText(urgencyLabel(left.urgencyLevel), urgencyLabel(right.urgencyLevel));
    case 'status':
      return compareNumber(STATUS_SORT_ORDER[left.status], STATUS_SORT_ORDER[right.status])
        || compareText(internalStatusLabel(left.status), internalStatusLabel(right.status));
    case 'category':
      return compareText(left.categoryName, right.categoryName);
    case 'reportedAt':
      return compareNumber(Date.parse(left.reportedAt), Date.parse(right.reportedAt));
    case 'primaryOfficer': {
      const leftAssignment = formatCaseAssignment(
        left.primaryOfficerId,
        left.primaryOfficerUsername,
        left.handlingUnitName,
        currentUserId,
      );
      const rightAssignment = formatCaseAssignment(
        right.primaryOfficerId,
        right.primaryOfficerUsername,
        right.handlingUnitName,
        currentUserId,
      );
      const leftLabel =
        leftAssignment.officerLabel ?? (leftAssignment.isUnassigned ? left.handlingUnitName ?? '' : '');
      const rightLabel =
        rightAssignment.officerLabel ?? (rightAssignment.isUnassigned ? right.handlingUnitName ?? '' : '');
      return compareText(leftLabel, rightLabel);
    }
    default:
      return 0;
  }
}

function compareText(left: string | null | undefined, right: string | null | undefined): number {
  return (left ?? '').localeCompare(right ?? '', 'vi', { numeric: true, sensitivity: 'base' });
}

function compareNumber(left: number, right: number): number {
  if (left === right) return 0;
  return left < right ? -1 : 1;
}

export function OfficerCasesPage() {
  const navigate = useNavigate();
  const { user } = useAuth();
  const currentUserId = getUserIdFromJwt();
  const jurisdictions = useMemo(() => getJwtJurisdictions(), [user?.username]);

  const scopeLevel = (user?.scopeLevel ?? jurisdictions[0]?.scope_level ?? 'WARD').toUpperCase();
  const hasRoutingPermission = canResolveRouting();
  const isInvestigator = user?.roles?.includes('INVESTIGATOR') ?? false;
  const isAdmin = useMemo(
    () => (user?.roles?.includes('ADMIN') ?? false) || deriveIsAdminFromStorage(),
    [user],
  );
  const isCommander = user?.roles?.includes('COMMANDER') ?? false;
  const { duty, loading: dutyLoading } = useMyDutyShift();

  const [queueTab, setQueueTab] = useState<QueueTab | null>(() =>
    deriveIsAdminFromStorage() ? 'all' : null,
  );

  const [provinces, setProvinces] = useState<ProvinceItem[]>([]);
  const [wards, setWards] = useState<WardItem[]>([]);
  const [locationProvinceCode, setLocationProvinceCode] = useState('');
  const [locationWardCode, setLocationWardCode] = useState('');
  const [page, setPage] = useState(0);
  const [statusFilter, setStatusFilter] = useState<InternalCaseStatus | ''>('');
  const [categoryFilter, setCategoryFilter] = useState('');
  const [urgencyFilter, setUrgencyFilter] = useState('');
  const [caseCodeFilter, setCaseCodeFilter] = useState('');
  const [debouncedCaseCodeFilter, setDebouncedCaseCodeFilter] = useState('');
  const [reportedFromFilter, setReportedFromFilter] = useState('');
  const [reportedToFilter, setReportedToFilter] = useState('');
  const [sortKey, setSortKey] = useState<CaseSortKey>('reportedAt');
  const [sortDirection, setSortDirection] = useState<SortDirection>('desc');
  const [officerFilter, setOfficerFilter] = useState('');
  const [notesFilter, setNotesFilter] = useState<NotesFilter>('');
  const [categories, setCategories] = useState<PublicCategory[]>([]);
  const [cases, setCases] = useState<InternalCaseSummary[]>([]);
  const [totalElements, setTotalElements] = useState(0);
  const [loading, setLoading] = useState(true);
  const [refreshing, setRefreshing] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [routingActionId, setRoutingActionId] = useState<string | null>(null);
  const [rejectTarget, setRejectTarget] = useState<PendingRoutingRequest | null>(null);
  const [rejectReason, setRejectReason] = useState('');
  const [retryKey, setRetryKey] = useState(0);
  const { items: pendingRouting, loading: pendingLoading } = usePendingRoutingRequests(
    hasRoutingPermission,
    retryKey,
  );

  const tabAllLabel = isCommander
    ? COPY.tabJurisdiction
    : scopeLevel === 'PROVINCE'
      ? 'Toàn tỉnh'
      : isNationalScopeLevel(scopeLevel)
        ? 'Toàn quốc'
        : COPY.tabAll;

  const tabs = useMemo(() => {
    if (isAdmin) return [];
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
  }, [isAdmin, tabAllLabel, hasRoutingPermission, queueTab, totalElements, pendingRouting.length]);

  useEffect(() => {
    if (isAdmin) { setQueueTab('all'); return; }
    if (dutyLoading) return;
    setQueueTab(duty?.onDuty ? 'unit' : 'mine');
  }, [duty, dutyLoading, isAdmin]);

  // Load provinces for admin and commander location filters
  useEffect(() => {
    if (!isAdmin && !isCommander) return;
    listProvinces().then(setProvinces).catch(() => {});
  }, [isAdmin, isCommander]);

  // Auto-set province for province-scope commander so ward list loads
  useEffect(() => {
    if (!isCommander || isNationalScopeLevel(scopeLevel) || scopeLevel === 'WARD') return;
    const jwtProvinceCode = jurisdictions[0]?.province_code;
    if (jwtProvinceCode) setLocationProvinceCode(jwtProvinceCode);
  }, [isCommander, scopeLevel, jurisdictions]);

  // Load wards when province selected
  useEffect(() => {
    if (!locationProvinceCode) { setWards([]); setLocationWardCode(''); return; }
    const province = provinces.find((p) => p.code === locationProvinceCode);
    if (!province) { setWards([]); return; }
    listWards(province.id).then(setWards).catch(() => setWards([]));
  }, [locationProvinceCode, provinces]);

  useEffect(() => {
    listPublicCategories().then(setCategories).catch(() => setCategories([]));
  }, []);

  useEffect(() => {
    const timer = window.setTimeout(() => setDebouncedCaseCodeFilter(caseCodeFilter), 450);
    return () => window.clearTimeout(timer);
  }, [caseCodeFilter]);

  useEffect(() => {
    setPage(0);
  }, [
    queueTab,
    statusFilter,
    categoryFilter,
    urgencyFilter,
    debouncedCaseCodeFilter,
    reportedFromFilter,
    reportedToFilter,
    officerFilter,
    notesFilter,
    locationProvinceCode,
    locationWardCode,
  ]);

  useEffect(() => {
    function onFocus() {
      setRetryKey((k) => k + 1);
    }
    window.addEventListener('focus', onFocus);
    return () => window.removeEventListener('focus', onFocus);
  }, []);

  // Primary update mechanism: live push (Story 21.4b). The window-focus refetch above
  // remains as a fallback in case the SSE connection was briefly down.
  useLiveNotifications(() => {
    setRetryKey((k) => k + 1);
  });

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
    if (cases.length === 0) {
      setLoading(true);
    } else {
      setRefreshing(true);
    }
    setError(null);
    const reportedRange = dateRangeToIso(reportedFromFilter, reportedToFilter);
    const useLocationFilter = isAdmin || (isCommander && queueTab === 'all');
    listInternalCases({
      page,
      size: PAGE_SIZE,
      status: statusFilter || null,
      categoryCode: categoryFilter || null,
      urgencyLevel: urgencyFilter || null,
      reportedFrom: reportedRange.from,
      reportedTo: reportedRange.to,
      assignedToMe: queueTab === 'mine',
      unitQueue: queueTab === 'unit',
      queuePhase: queueTab === 'unit' && isInvestigator ? 'INVESTIGATION' : undefined,
      search: debouncedCaseCodeFilter.trim() || null,
      provinceCode: useLocationFilter ? locationProvinceCode || null : null,
      wardCode: useLocationFilter ? locationWardCode || null : null,
    })
      .then((result) => {
        if (!cancelled) {
          setCases(result.content);
          setTotalElements(result.totalElements);
          setLoading(false);
          setRefreshing(false);
        }
      })
      .catch(() => {
        if (!cancelled) {
          if (cases.length === 0) {
            setCases([]);
            setTotalElements(0);
          }
          setError(COPY.loadError);
          setLoading(false);
          setRefreshing(false);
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
    urgencyFilter,
    debouncedCaseCodeFilter,
    reportedFromFilter,
    reportedToFilter,
    currentUserId,
    retryKey,
    isInvestigator,
    isAdmin,
    isCommander,
    locationProvinceCode,
    locationWardCode,
  ]);

  const displayedCases = useMemo(() => {
    const officerQuery = officerFilter.trim().toLowerCase();
    const filtered = cases.filter((c) => {
      if (officerQuery) {
        const assignment = formatCaseAssignment(
          c.primaryOfficerId,
          c.primaryOfficerUsername,
          c.handlingUnitName,
          currentUserId,
        );
        const haystack = [
          assignment.officerLabel,
          c.primaryOfficerUsername,
          c.handlingUnitName,
        ]
          .filter(Boolean)
          .join(' ')
          .toLowerCase();
        if (!haystack.includes(officerQuery)) return false;
      }
      if (notesFilter === 'happeningNow' && !c.isHappeningNow) return false;
      if (notesFilter === 'weapon' && !c.hasWeapon) return false;
      if (notesFilter === 'mine' && c.primaryOfficerId !== currentUserId) return false;
      if (notesFilter === 'unassigned' && c.primaryOfficerId) return false;
      return true;
    });
    return [...filtered].sort((left, right) => {
      const order = compareCases(left, right, sortKey, currentUserId);
      return sortDirection === 'asc' ? order : -order;
    });
  }, [cases, officerFilter, notesFilter, currentUserId, sortDirection, sortKey]);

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

  const urgencyOptions = useMemo(
    () => [
      { value: '', label: COPY.filterAll },
      ...URGENCY_FILTER_VALUES.filter((v) => v !== '').map((v) => ({
        value: v,
        label: urgencyLabel(v),
      })),
    ],
    [],
  );

  const notesOptions = useMemo(
    () => [
      { value: '', label: COPY.filterAll },
      { value: 'happeningNow', label: COPY.notesHappeningNow },
      { value: 'weapon', label: COPY.notesWeapon },
      { value: 'mine', label: COPY.notesMine },
      { value: 'unassigned', label: COPY.notesUnassigned },
    ],
    [],
  );

  const emptyCasesMessage = useMemo(() => {
    if (queueTab === 'mine') return COPY.emptyMine;
    if (queueTab === 'unit') {
      return isInvestigator ? COPY.emptyUnitInvestigation : COPY.emptyUnit;
    }
    return COPY.emptyAll;
  }, [queueTab, isInvestigator]);

  function toggleSort(nextKey: CaseSortKey) {
    if (sortKey === nextKey) {
      setSortDirection((current) => (current === 'asc' ? 'desc' : 'asc'));
      return;
    }
    setSortKey(nextKey);
    setSortDirection(nextKey === 'reportedAt' ? 'desc' : 'asc');
  }

  const caseColumns = useMemo((): FilterableColumn<InternalCaseSummary>[] => {
    return [
      {
        id: 'caseCode',
        label: COPY.filterCaseCode,
        minWidth: 'min-w-[200px]',
        filter: {
          type: 'text',
          value: caseCodeFilter,
          onChange: setCaseCodeFilter,
          placeholder: COPY.filterCaseCodePlaceholder,
        },
        sort: {
          direction: sortKey === 'caseCode' ? sortDirection : null,
          onToggle: () => toggleSort('caseCode'),
        },
        render: (c) => <CaseCode>{c.caseCode}</CaseCode>,
      },
      {
        id: 'urgency',
        label: COPY.filterUrgency,
        minWidth: 'min-w-[150px]',
        filter: {
          type: 'select',
          value: urgencyFilter,
          onChange: setUrgencyFilter,
          options: urgencyOptions,
        },
        sort: {
          direction: sortKey === 'urgency' ? sortDirection : null,
          onToggle: () => toggleSort('urgency'),
        },
        render: (c) => (
          <div className="flex items-center gap-2">
            <TintedStatusBadge badge={urgencyTinted(c.urgencyLevel)} />
          </div>
        ),
      },
      {
        id: 'status',
        label: COPY.filterStatus,
        minWidth: 'min-w-[200px]',
        filter: {
          type: 'select',
          value: statusFilter,
          onChange: (v) => setStatusFilter(v as InternalCaseStatus | ''),
          options: statusOptions,
        },
        sort: {
          direction: sortKey === 'status' ? sortDirection : null,
          onToggle: () => toggleSort('status'),
        },
        render: (c) => {
          const statusBadge = internalStatusTinted(c.status);
          return (
            <span
              className="inline-block rounded px-1.5 py-0.5 text-[10px] font-medium"
              style={{ color: statusBadge.color, backgroundColor: statusBadge.bg }}
            >
              {statusBadge.label}
            </span>
          );
        },
      },
      {
        id: 'category',
        label: COPY.filterCategory,
        minWidth: 'min-w-[220px]',
        cellClassName: 'max-w-[260px] truncate text-xs font-medium',
        filter: {
          type: 'select',
          value: categoryFilter,
          onChange: setCategoryFilter,
          options: categoryOptions,
        },
        sort: {
          direction: sortKey === 'category' ? sortDirection : null,
          onToggle: () => toggleSort('category'),
        },
        render: (c) => c.categoryName,
      },
      {
        id: 'reportedAt',
        label: COPY.filterReportedAt,
        minWidth: 'min-w-[250px]',
        cellClassName: 'whitespace-nowrap text-xs text-muted-foreground',
        filter: {
          type: 'dateRange',
          fromValue: reportedFromFilter,
          toValue: reportedToFilter,
          onFromChange: setReportedFromFilter,
          onToChange: setReportedToFilter,
          fromLabel: COPY.filterReportedFrom,
          toLabel: COPY.filterReportedTo,
        },
        sort: {
          direction: sortKey === 'reportedAt' ? sortDirection : null,
          onToggle: () => toggleSort('reportedAt'),
        },
        render: (c) => formatInternalDate(c.reportedAt),
      },
      {
        id: 'primaryOfficer',
        label: COPY.filterPrimaryOfficer,
        minWidth: 'min-w-[220px]',
        cellClassName: 'max-w-[220px] truncate text-xs text-muted-foreground',
        filter: {
          type: 'text',
          value: officerFilter,
          onChange: setOfficerFilter,
          placeholder: COPY.filterOfficerPlaceholder,
        },
        sort: {
          direction: sortKey === 'primaryOfficer' ? sortDirection : null,
          onToggle: () => toggleSort('primaryOfficer'),
        },
        render: (c) => {
          const assignment = formatCaseAssignment(
            c.primaryOfficerId,
            c.primaryOfficerUsername,
            c.handlingUnitName,
            currentUserId,
          );
          return (
            assignment.officerLabel ??
            (assignment.isUnassigned ? c.handlingUnitName ?? '—' : '—')
          );
        },
      },
      {
        id: 'notes',
        label: COPY.filterNotes,
        minWidth: 'min-w-[190px]',
        cellClassName: 'min-w-[190px] whitespace-normal',
        filter: {
          type: 'select',
          value: notesFilter,
          onChange: (v) => setNotesFilter(v as NotesFilter),
          options: notesOptions,
        },
        render: (c) => {
          const assignment = formatCaseAssignment(
            c.primaryOfficerId,
            c.primaryOfficerUsername,
            c.handlingUnitName,
            currentUserId,
          );
          return (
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
          );
        },
      },
    ];
  }, [
    caseCodeFilter,
    urgencyFilter,
    statusFilter,
    categoryFilter,
    reportedFromFilter,
    reportedToFilter,
    officerFilter,
    notesFilter,
    urgencyOptions,
    statusOptions,
    categoryOptions,
    notesOptions,
    currentUserId,
    sortDirection,
    sortKey,
  ]);

  const pendingColumns = useMemo((): FilterableColumn<PendingRoutingRequest>[] => {
    return [
      {
        id: 'caseCode',
        label: 'Mã vụ việc',
        minWidth: 'min-w-[160px]',
        render: (item) => <CaseCode>{item.caseCode}</CaseCode>,
      },
      {
        id: 'routing',
        label: 'Chuyển giao',
        minWidth: 'min-w-[260px]',
        cellClassName: 'max-w-[280px] text-xs text-muted-foreground',
        render: (item) => (
          <div className="flex flex-col gap-1">
            <AppChip label={routingTypeLabel(item.routingType)} variant="outlined" />
            <span className="truncate">
              {item.fromUnitName} → {item.toUnitName}
            </span>
          </div>
        ),
      },
      {
        id: 'reason',
        label: 'Lý do',
        minWidth: 'min-w-[220px]',
        cellClassName: 'max-w-[320px] truncate text-xs text-foreground/80',
        render: (item) => item.reason,
      },
      {
        id: 'actions',
        label: 'Thao tác',
        minWidth: 'min-w-[190px]',
        cellClassName: 'text-right',
        render: (item) => (
          <div className="flex justify-end gap-1.5">
            <AppButton
              variant="contained"
              disabled={routingActionId === item.routingRequestId}
              onClick={(event) => {
                event.stopPropagation();
                setRoutingActionId(item.routingRequestId);
                void acceptRoutingRequest(item.routingRequestId)
                  .then(() => setRetryKey((k) => k + 1))
                  .catch(() => setError(COPY.routingActionError))
                  .finally(() => setRoutingActionId(null));
              }}
            >
              {COPY.routingAccept}
            </AppButton>
            <AppButton
              variant="outlined"
              disabled={routingActionId === item.routingRequestId}
              onClick={(event) => {
                event.stopPropagation();
                setRejectTarget(item);
                setRejectReason('');
              }}
            >
              {COPY.routingReject}
            </AppButton>
          </div>
        ),
      },
    ];
  }, [routingActionId]);

  const CASE_TABLE_COL_COUNT = caseColumns.length;

  if (queueTab === null || (!isAdmin && dutyLoading)) {
    return (
      <div className="mx-auto w-full px-6 py-7 pb-20">
        <AppPageHeader title={COPY.title} subtitle={COPY.subtitle} />
        <FilterableTableSkeleton cols={CASE_TABLE_COL_COUNT} />
      </div>
    );
  }

  // Determine which location selectors to show
  const showProvinceSelector =
    isAdmin || (isCommander && (queueTab === 'all') && isNationalScopeLevel(scopeLevel));
  const showWardSelector =
    (isAdmin || (isCommander && queueTab === 'all')) &&
    (isNationalScopeLevel(scopeLevel)
      ? locationProvinceCode !== ''
      : scopeLevel === 'PROVINCE' || scopeLevel === 'ALL');

  const pageSubtitle = isAdmin
    ? COPY.subtitleAdmin
    : isCommander
      ? COPY.subtitleCommander
      : COPY.subtitle;

  return (
    <div className="mx-auto w-full px-6 py-7 pb-20">
      <AppPageHeader
        title={COPY.title}
        subtitle={pageSubtitle}
        actions={!isAdmin ? <DutyShiftChip duty={duty} loading={dutyLoading} /> : undefined}
      />

      {!isAdmin && (
        <UnderlineTabs
          tabs={tabs}
          activeId={queueTab}
          onChange={(id) => setQueueTab(id as QueueTab)}
          className="mb-4"
        />
      )}

      {(showProvinceSelector || showWardSelector) && (
        <div className="mb-4 flex flex-wrap items-end gap-3">
          {showProvinceSelector && (
            <div className="min-w-[200px] max-w-xs">
              <AppSelect
                label={COPY.filterProvince}
                value={locationProvinceCode}
                onChange={(v) => { setLocationProvinceCode(v); setLocationWardCode(''); }}
                options={[
                  { value: '', label: COPY.filterAllProvinces },
                  ...provinces.map((p) => ({ value: p.code, label: p.name })),
                ]}
              />
            </div>
          )}
          {showWardSelector && (
            <div className="min-w-[200px] max-w-xs">
              <AppSelect
                label={COPY.filterWard}
                value={locationWardCode}
                onChange={setLocationWardCode}
                disabled={wards.length === 0 && !locationProvinceCode}
                options={[
                  { value: '', label: COPY.filterAllWards },
                  ...wards.map((w) => ({ value: w.code, label: w.name })),
                ]}
              />
            </div>
          )}
        </div>
      )}

      {queueTab === 'pending' ? (
        pendingLoading ? (
          <FilterableTableSkeleton cols={4} />
        ) : pendingRouting.length === 0 ? (
          <AppEmptyState
            title={COPY.emptyPending}
            description="Không có yêu cầu chuyển phạm vi nào đang chờ xử lý."
            icon={<FileText className="h-10 w-10" />}
          />
        ) : (
          <FilterableDataTable
            columns={pendingColumns}
            data={pendingRouting}
            rowKey={(item) => item.routingRequestId}
            emptyMessage={COPY.emptyPending}
            minTableWidth="min-w-[980px]"
          />
        )
      ) : (
        <FilterableDataTable
          columns={caseColumns}
          data={displayedCases}
          rowKey={(c) => c.id}
          loading={loading}
          refreshing={refreshing}
          error={error}
          onRetry={() => setRetryKey((k) => k + 1)}
          retryLabel={COPY.retry}
          emptyMessage={emptyCasesMessage}
          filteredEmptyMessage={COPY.emptyFiltered}
          hasUnfilteredData={cases.length > 0}
          onRowClick={(c) => navigate(`/internal/cases/${c.id}`)}
        />
      )}

      {!loading && !error && queueTab !== 'pending' && displayedCases.length > 0 && (
        <p className="mt-3.5 text-center text-[11.5px] text-muted-foreground/80">
          Hiển thị {displayedCases.length} / {totalElements} {COPY.showingCases}
          {totalPages > 1 ? ` · Trang ${page + 1}/${totalPages}` : ''}
        </p>
      )}

      {!loading && !error && queueTab !== 'pending' && totalPages > 1 && (
        <div className="mt-2 flex justify-center gap-2">
          <AppButton
            variant="outlined"
            disabled={page <= 0}
            onClick={() => setPage((p) => Math.max(0, p - 1))}
          >
            {COPY.pagePrev}
          </AppButton>
          <AppButton
            variant="outlined"
            disabled={page + 1 >= totalPages}
            onClick={() => setPage((p) => p + 1)}
          >
            {COPY.pageNext}
          </AppButton>
        </div>
      )}

      {queueTab === 'pending' && error ? (
        <div className="mt-4">
          <AppAlert severity="error">{error}</AppAlert>
        </div>
      ) : null}

      <AppDialog
        open={rejectTarget !== null}
        onClose={() => {
          setRejectTarget(null);
          setRejectReason('');
        }}
        title={COPY.routingRejectTitle}
        description={COPY.routingRejectDescription}
        actions={
          <>
            <AppButton
              variant="text"
              onClick={() => {
                setRejectTarget(null);
                setRejectReason('');
              }}
            >
              Hủy
            </AppButton>
            <AppButton variant="contained" color="error" onClick={() => void handleRejectConfirm()}>
              {COPY.routingReject}
            </AppButton>
          </>
        }
      >
        <AppTextarea
          label="Lý do"
          value={rejectReason}
          onChange={(event) => setRejectReason(event.target.value)}
          minRows={3}
        />
      </AppDialog>
    </div>
  );
}
