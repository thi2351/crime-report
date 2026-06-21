import { useState, useEffect } from 'react';
import { useNavigate } from 'react-router-dom';
import { Search, ChevronRight, FileText, Paperclip } from 'lucide-react';
import {
  listMyCases,
  type CitizenCaseSummary,
  type PublicCaseStatus,
} from '@/features/report-case/api/reportCaseApi';

// ── Status helpers ────────────────────────────────────────────────────────────

function statusLabel(s: PublicCaseStatus): string {
  switch (s) {
    case 'RECEIVED':    return 'Đã tiếp nhận';
    case 'UNDER_REVIEW': return 'Đang xem xét';
    case 'IN_PROGRESS': return 'Đang điều tra';
    case 'COMPLETED':   return 'Đã đóng';
    case 'REJECTED':    return 'Từ chối';
  }
}

type BadgeVariant = 'default' | 'blue' | 'amber' | 'green' | 'gray';

function statusVariant(s: PublicCaseStatus): BadgeVariant {
  switch (s) {
    case 'RECEIVED':    return 'default';
    case 'UNDER_REVIEW': return 'blue';
    case 'IN_PROGRESS': return 'amber';
    case 'COMPLETED':   return 'green';
    case 'REJECTED':    return 'gray';
  }
}

const BADGE_CLASSES: Record<BadgeVariant, string> = {
  default: 'bg-[#F4F6F9] text-[#1E3A5F] border border-[#D8DEE6]',
  blue:    'bg-[#1E3A5F]/10 text-[#1E3A5F] border border-[#1E3A5F]/20',
  amber:   'bg-[#9A6700]/10 text-[#9A6700] border border-[#9A6700]/30',
  green:   'bg-[#1B6B3A]/10 text-[#1B6B3A] border border-[#1B6B3A]/30',
  gray:    'bg-gray-100 text-gray-500 border border-gray-200',
};

function StatusBadge({ status }: { status: PublicCaseStatus }) {
  return (
    <span className={`inline-flex items-center rounded px-2 py-0.5 text-xs font-medium ${BADGE_CLASSES[statusVariant(status)]}`}>
      {statusLabel(status)}
    </span>
  );
}

function formatDate(iso: string): string {
  return new Date(iso).toLocaleString('vi-VN', {
    day: '2-digit', month: '2-digit', year: 'numeric',
    hour: '2-digit', minute: '2-digit',
  });
}

// ── Filter tabs ───────────────────────────────────────────────────────────────

const STATUS_TABS: Array<{ label: string; value: PublicCaseStatus | null }> = [
  { label: 'Tất cả', value: null },
  { label: 'Đã tiếp nhận', value: 'RECEIVED' },
  { label: 'Đang xem xét', value: 'UNDER_REVIEW' },
  { label: 'Đang điều tra', value: 'IN_PROGRESS' },
  { label: 'Đã đóng', value: 'COMPLETED' },
  { label: 'Từ chối', value: 'REJECTED' },
];

// ── Skeleton ──────────────────────────────────────────────────────────────────

function CardSkeleton() {
  return (
    <div className="rounded-lg border border-[#D8DEE6] bg-white p-4 animate-pulse">
      <div className="flex items-start justify-between gap-3">
        <div className="flex-1 space-y-2">
          <div className="flex gap-2">
            <div className="h-4 w-28 rounded bg-[#D8DEE6]" />
            <div className="h-4 w-20 rounded bg-[#D8DEE6]" />
          </div>
          <div className="h-3.5 w-3/4 rounded bg-[#D8DEE6]" />
          <div className="h-3 w-1/2 rounded bg-[#D8DEE6]" />
        </div>
        <div className="h-4 w-4 rounded bg-[#D8DEE6]" />
      </div>
    </div>
  );
}

// ── Component ─────────────────────────────────────────────────────────────────

export function MyReportsPage() {
  const navigate = useNavigate();
  const [statusFilter, setStatusFilter] = useState<PublicCaseStatus | null>(null);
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
    return () => { cancelled = true; };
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
    <div className="mx-auto w-full max-w-lg px-4 py-6 space-y-4">
      {/* Header */}
      <div className="flex items-center justify-between">
        <h1 className="text-xl font-semibold text-[#1E3A5F]">Báo cáo của tôi</h1>
        <button
          onClick={() => navigate('/report/new')}
          className="px-3 py-2 bg-[#1E3A5F] text-white text-sm font-medium rounded-md hover:bg-[#16304f] transition-colors"
        >
          + Báo cáo mới
        </button>
      </div>

      {/* Status filter tabs */}
      <div className="flex gap-1.5 overflow-x-auto pb-0.5">
        {STATUS_TABS.map((tab) => (
          <button
            key={tab.label}
            onClick={() => setStatusFilter(tab.value)}
            className={`shrink-0 rounded-full border px-3 py-1.5 text-xs font-medium transition-colors ${
              statusFilter === tab.value
                ? 'border-[#1E3A5F] bg-[#1E3A5F] text-white'
                : 'border-[#D8DEE6] bg-white text-gray-600 hover:border-[#1E3A5F]/40'
            }`}
          >
            {tab.label}
          </button>
        ))}
      </div>

      {/* Search */}
      <div className="relative">
        <Search className="absolute left-3 top-3 h-4 w-4 text-gray-400" />
        <input
          type="search"
          value={query}
          onChange={(e) => setQuery(e.target.value)}
          placeholder="Tìm theo mã, danh mục hoặc mô tả..."
          className="w-full rounded-md border border-[#D8DEE6] bg-white pl-9 pr-3 py-2.5 text-sm focus:outline-none focus:ring-2 focus:ring-[#1E3A5F] focus:border-transparent"
        />
      </div>

      {/* Content */}
      {loading ? (
        <div className="space-y-2">
          <CardSkeleton />
          <CardSkeleton />
          <CardSkeleton />
        </div>
      ) : error ? (
        <div className="rounded-lg border border-red-200 bg-red-50 p-6 text-center">
          <p className="text-sm text-red-600">{error}</p>
          <button
            onClick={() => setRetryKey((k) => k + 1)}
            className="mt-3 text-sm text-red-700 underline"
          >
            Thử lại
          </button>
        </div>
      ) : filtered.length === 0 ? (
        <div className="rounded-lg border border-[#D8DEE6] bg-white p-10 text-center">
          <FileText className="mx-auto mb-3 h-10 w-10 text-gray-300" />
          <p className="text-sm text-gray-500">
            {query ? 'Không tìm thấy kết quả phù hợp' : 'Bạn chưa có báo cáo nào'}
          </p>
          {!query && statusFilter === null && (
            <button
              onClick={() => navigate('/report/new')}
              className="mt-4 rounded-md bg-[#1E3A5F] px-4 py-2 text-sm text-white hover:bg-[#16304f] transition-colors"
            >
              Tạo báo cáo đầu tiên
            </button>
          )}
        </div>
      ) : (
        <div className="space-y-2">
          {filtered.map((c) => (
            <div
              key={c.caseCode}
              role="button"
              tabIndex={0}
              onClick={() => navigate(`/my-reports/${encodeURIComponent(c.caseCode)}`)}
              onKeyDown={(e) => e.key === 'Enter' && navigate(`/my-reports/${encodeURIComponent(c.caseCode)}`)}
              className="w-full rounded-lg border border-[#D8DEE6] bg-white p-4 cursor-pointer hover:border-[#1E3A5F]/40 hover:shadow-sm transition-all"
            >
              <div className="flex items-start justify-between gap-3">
                <div className="flex-1 min-w-0">
                  <div className="flex items-center gap-2 mb-1 flex-wrap">
                    <span className="font-mono text-xs font-semibold text-[#1E3A5F]">{c.caseCode}</span>
                    <StatusBadge status={c.publicStatus} />
                  </div>
                  <p className="text-sm text-gray-800 line-clamp-2">{c.descriptionSummary}</p>
                  <div className="mt-2 flex items-center gap-2 flex-wrap text-xs text-gray-400">
                    <span>{c.categoryName}</span>
                    <span>·</span>
                    <span>{formatDate(c.reportedAt)}</span>
                    {c.evidenceSummary.totalFiles > 0 && (
                      <>
                        <span>·</span>
                        <span className="flex items-center gap-0.5">
                          <Paperclip className="h-3 w-3" />
                          {c.evidenceSummary.totalFiles}
                        </span>
                      </>
                    )}
                    {c.evidenceSummary.expired > 0 && (
                      <>
                        <span>·</span>
                        <span className="text-amber-600">
                          {c.evidenceSummary.expired} hết hạn
                        </span>
                      </>
                    )}
                  </div>
                </div>
                <ChevronRight className="h-4 w-4 text-gray-400 shrink-0 mt-1" />
              </div>
            </div>
          ))}
        </div>
      )}

      {/* Footer count */}
      {!loading && !error && (
        <p className="text-center text-xs text-gray-400">
          {query ? `${filtered.length} / ` : ''}{totalElements} báo cáo
        </p>
      )}
    </div>
  );
}
