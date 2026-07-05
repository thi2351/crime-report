import { useEffect, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { ChevronRight, FileText, Plus } from 'lucide-react';

import { useAuth } from '@/features/auth/AuthProvider';
import { listMyCases, type CitizenCaseSummary } from '@/features/report-case/api/reportCaseApi';
import {
  citizenStatusBadge,
  citizenStatusDotColor,
  TintedStatusBadge,
} from '@/features/report-case/citizenCaseUi';
import { CaseCode } from '@/shared/components/CaseCode';
import { StatusDot } from '@/shared/components/StatusDot';
import { UnifiedList, UnifiedListRow } from '@/shared/components/UnifiedList';

function formatDate(iso: string): string {
  return new Date(iso).toLocaleString('vi-VN', {
    day: '2-digit',
    month: '2-digit',
    year: 'numeric',
    hour: '2-digit',
    minute: '2-digit',
  });
}

export function CitizenHomePage() {
  const { user } = useAuth();
  const navigate = useNavigate();
  const [recentCases, setRecentCases] = useState<CitizenCaseSummary[]>([]);

  const displayName = user?.fullName ?? user?.username ?? '';

  useEffect(() => {
    listMyCases(null, 0, 3)
      .then((page) => setRecentCases(page.content))
      .catch(() => setRecentCases([]));
  }, []);

  return (
    <div className="mx-auto max-w-[600px] px-5 pb-20 pt-11">
      <div className="mb-9">
        <p className="mb-1 text-[11px] font-semibold uppercase tracking-wider text-muted-foreground">
          Xin chào
        </p>
        <h1 className="mb-2 text-[26px] font-bold text-foreground">{displayName}</h1>
        <p className="text-[13.5px] leading-relaxed text-ink-secondary">
          Bạn có thể gửi báo cáo về các vụ việc tội phạm hoặc theo dõi tiến trình xử lý các báo
          cáo đã gửi.
        </p>
      </div>

      <div className="mb-9 grid grid-cols-1 gap-3 sm:grid-cols-2">
        <Link
          to="/report/new"
          className="flex flex-col gap-6 rounded-lg bg-primary p-5 text-left transition-colors hover:bg-primary/90"
        >
          <div className="flex h-8 w-8 items-center justify-center rounded-md bg-white/10">
            <Plus className="h-4 w-4 text-white" />
          </div>
          <div>
            <div className="mb-0.5 text-sm font-bold text-white">Báo cáo mới</div>
            <div className="text-[11.5px] text-white/45">Gửi vụ việc để tiếp nhận</div>
          </div>
        </Link>

        <Link
          to="/my-reports"
          className="flex flex-col gap-6 rounded-lg border border-border bg-card p-5 text-left transition-colors hover:border-input"
        >
          <div className="flex h-8 w-8 items-center justify-center rounded-md bg-canvas">
            <FileText className="h-4 w-4 text-foreground/80" />
          </div>
          <div>
            <div className="mb-0.5 text-sm font-bold text-foreground">Báo cáo của tôi</div>
            <div className="text-[11.5px] text-muted-foreground">
              {recentCases.length > 0
                ? `${recentCases.length} báo cáo gần đây`
                : 'Theo dõi báo cáo đã gửi'}
            </div>
          </div>
        </Link>
      </div>

      <div>
        <div className="mb-3 flex items-center justify-between">
          <h2 className="text-[13px] font-semibold text-foreground">Hoạt động gần đây</h2>
          <Link
            to="/my-reports"
            className="text-xs text-ink-secondary underline decoration-ink-secondary/30 underline-offset-2"
          >
            Xem tất cả
          </Link>
        </div>

        {recentCases.length === 0 ? (
          <p className="rounded-lg border border-border bg-card px-4 py-8 text-center text-sm text-muted-foreground">
            Chưa có báo cáo nào.
          </p>
        ) : (
          <UnifiedList>
            {recentCases.map((c, i) => (
              <UnifiedListRow
                key={c.caseCode}
                onClick={() => navigate(`/my-reports/${c.caseCode}`)}
                isLast={i === recentCases.length - 1}
              >
                <StatusDot color={citizenStatusDotColor(c.publicStatus)} />
                <div className="min-w-0 flex-1">
                  <div className="mb-0.5 flex flex-wrap items-center gap-2">
                    <CaseCode>{c.caseCode}</CaseCode>
                    <TintedStatusBadge badge={citizenStatusBadge(c.publicStatus)} />
                  </div>
                  <p className="text-xs text-muted-foreground">
                    {c.categoryName} · {formatDate(c.reportedAt)}
                  </p>
                </div>
                <ChevronRight className="h-3.5 w-3.5 shrink-0 text-input" />
              </UnifiedListRow>
            ))}
          </UnifiedList>
        )}
      </div>
    </div>
  );
}
