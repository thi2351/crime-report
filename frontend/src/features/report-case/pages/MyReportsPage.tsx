import { useState, useEffect } from 'react';
import { useNavigate } from 'react-router-dom';
import { Search, ChevronRight, FileText, Paperclip, Plus } from 'lucide-react';
import {
  listMyCases,
  type CitizenCaseSummary,
  type PublicCaseStatus,
} from '@/features/report-case/api/reportCaseApi';
import {
  CITIZEN_STATUS_LABELS,
  citizenStatusBadge,
  citizenStatusDotColor,
} from '@/features/report-case/citizenCaseUi';
import { formatDateTime } from '@/shared/formatDateTime';
import { CaseCode } from '@/shared/components/CaseCode';
import { StatusDot } from '@/shared/components/StatusDot';
import { TintedStatusBadge } from '@/shared/components/TintedStatusBadge';
import { UnderlineTabs } from '@/shared/components/UnderlineTabs';
import { UnifiedList, UnifiedListRow } from '@/shared/components/UnifiedList';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';

const STATUS_TABS = [
  { id: 'all', label: 'Tất cả', value: null as PublicCaseStatus | null },
  { id: 'RECEIVED', label: CITIZEN_STATUS_LABELS.RECEIVED, value: 'RECEIVED' as const },
  { id: 'UNDER_REVIEW', label: CITIZEN_STATUS_LABELS.UNDER_REVIEW, value: 'UNDER_REVIEW' as const },
  { id: 'IN_PROGRESS', label: CITIZEN_STATUS_LABELS.IN_PROGRESS, value: 'IN_PROGRESS' as const },
  { id: 'COMPLETED', label: CITIZEN_STATUS_LABELS.COMPLETED, value: 'COMPLETED' as const },
  { id: 'REJECTED', label: CITIZEN_STATUS_LABELS.REJECTED, value: 'REJECTED' as const },
];

function CardSkeleton() {
  return (
    <div className="animate-pulse border-b border-row-divider px-4 py-4">
      <div className="mb-2 h-4 w-32 rounded bg-border" />
      <div className="h-3 w-full rounded bg-border" />
    </div>
  );
}

export function MyReportsPage() {
  const navigate = useNavigate();
  const [activeTab, setActiveTab] = useState('all');
  const statusFilter = STATUS_TABS.find((t) => t.id === activeTab)?.value ?? null;
  const [cases, setCases] = useState<CitizenCaseSummary[]>([]);
  const [totalElements, setTotalElements] = useState(0);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [query, setQuery] = useState('');
  const [retryKey, setRetryKey] = useState(0);

  useEffect(() => {
    let cancelled = false;
    setLoading(true);
    setError(null);
    listMyCases(statusFilter)
      .then((page) => {
        if (!cancelled) {
          setCases(page.content);
          setTotalElements(page.totalElements);
          setLoading(false);
        }
      })
      .catch(() => {
        if (!cancelled) {
          setError('Không thể tải danh sách báo cáo. Vui lòng thử lại.');
          setLoading(false);
        }
      });
    return () => {
      cancelled = true;
    };
  }, [statusFilter, retryKey]);

  const filtered = query.trim()
    ? cases.filter(
        (c) =>
          c.caseCode.toLowerCase().includes(query.toLowerCase()) ||
          c.categoryName.toLowerCase().includes(query.toLowerCase()) ||
          c.descriptionSummary.toLowerCase().includes(query.toLowerCase()),
      )
    : cases;

  return (
    <div className="mx-auto w-full max-w-[680px] px-5 pb-20 pt-7">
      <div className="mb-5 flex items-start justify-between gap-4">
        <div>
          <h1 className="mb-0.5 text-[21px] font-bold text-foreground">Báo cáo của tôi</h1>
          <p className="text-[12.5px] text-muted-foreground">
            {totalElements} báo cáo
          </p>
        </div>
        <Button
          size="sm"
          className="h-9 shrink-0 gap-1.5"
          onClick={() => navigate('/report/new')}
        >
          <Plus className="h-3.5 w-3.5" />
          Báo cáo mới
        </Button>
      </div>

      <UnderlineTabs
        tabs={STATUS_TABS.map((t) => ({ id: t.id, label: t.label }))}
        activeId={activeTab}
        onChange={setActiveTab}
        className="mb-4"
      />

      <div className="relative mb-4">
        <Search className="pointer-events-none absolute left-3 top-1/2 h-3.5 w-3.5 -translate-y-1/2 text-muted-foreground" />
        <Input
          type="search"
          value={query}
          onChange={(e) => setQuery(e.target.value)}
          placeholder="Tìm theo mã, danh mục hoặc mô tả..."
          className="h-[38px] bg-card pl-9"
        />
      </div>

      {loading ? (
        <UnifiedList>
          <CardSkeleton />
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
            Thử lại
          </button>
        </div>
      ) : filtered.length === 0 ? (
        <div className="rounded-lg border border-border bg-card p-10 text-center">
          <FileText className="mx-auto mb-3 h-10 w-10 text-muted-foreground/40" />
          <p className="text-sm text-muted-foreground">
            {query ? 'Không tìm thấy kết quả phù hợp' : 'Bạn chưa có báo cáo nào'}
          </p>
          {!query && statusFilter === null && (
            <Button className="mt-4" onClick={() => navigate('/report/new')}>
              Tạo báo cáo đầu tiên
            </Button>
          )}
        </div>
      ) : (
        <UnifiedList>
          {filtered.map((c, i) => (
            <UnifiedListRow
              key={c.caseCode}
              onClick={() => navigate(`/my-reports/${encodeURIComponent(c.caseCode)}`)}
              isLast={i === filtered.length - 1}
            >
              <StatusDot color={citizenStatusDotColor(c.publicStatus)} />
              <div className="min-w-0 flex-1">
                <div className="mb-1 flex flex-wrap items-center gap-2">
                  <CaseCode>{c.caseCode}</CaseCode>
                  <TintedStatusBadge badge={citizenStatusBadge(c.publicStatus)} compact />
                </div>
                <p className="mb-0.5 text-[13px] font-semibold text-foreground">{c.categoryName}</p>
                <p className="line-clamp-2 text-xs leading-snug text-muted-foreground">
                  {c.descriptionSummary}
                </p>
                <div className="mt-1.5 flex flex-wrap items-center gap-2 text-[11px] text-muted-foreground/80">
                  <span>{formatDateTime(c.reportedAt)}</span>
                  {c.evidenceSummary.totalFiles > 0 && (
                    <>
                      <span>·</span>
                      <span className="flex items-center gap-0.5">
                        <Paperclip className="h-3 w-3" />
                        {c.evidenceSummary.totalFiles} tệp đính kèm
                      </span>
                    </>
                  )}
                </div>
              </div>
              <ChevronRight className="mt-0.5 h-3.5 w-3.5 shrink-0 text-input" />
            </UnifiedListRow>
          ))}
        </UnifiedList>
      )}

      {!loading && !error && (
        <p className="mt-3.5 text-center text-[11.5px] text-muted-foreground/80">
          {query ? `${filtered.length} / ` : ''}
          {totalElements} báo cáo
        </p>
      )}
    </div>
  );
}
