import { useState, useEffect } from 'react';
import { useParams, useNavigate, Link } from 'react-router-dom';
import { ArrowLeft, MapPin, Calendar, Clock, Paperclip, ExternalLink } from 'lucide-react';
import {
  getCaseDetail,
  type CaseDetail,
  type EvidenceItem,
  type PublicCaseStatus,
} from '@/features/report-case/api/reportCaseApi';
import { fetchEvidenceBlob } from '@/features/evidence/api/evidenceApi';
import { resolveLocationLabels } from '@/features/report-case/api/locationApi';
import { ApiError } from '@/shared/api/types';

// ── Status helpers ─────────────────────────────────────────────────────────────

function statusLabel(s: PublicCaseStatus): string {
  switch (s) {
    case 'RECEIVED':     return 'Đã tiếp nhận';
    case 'UNDER_REVIEW': return 'Đang xem xét';
    case 'IN_PROGRESS':  return 'Đang điều tra';
    case 'COMPLETED':    return 'Đã đóng';
    case 'REJECTED':     return 'Từ chối';
  }
}

type BadgeVariant = 'default' | 'blue' | 'amber' | 'green' | 'gray';

function statusVariant(s: PublicCaseStatus): BadgeVariant {
  switch (s) {
    case 'RECEIVED':     return 'default';
    case 'UNDER_REVIEW': return 'blue';
    case 'IN_PROGRESS':  return 'amber';
    case 'COMPLETED':    return 'green';
    case 'REJECTED':     return 'gray';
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

function formatDate(iso: string | null): string {
  if (!iso) return '—';
  return new Date(iso).toLocaleString('vi-VN', {
    day: '2-digit', month: '2-digit', year: 'numeric',
    hour: '2-digit', minute: '2-digit',
  });
}

function uploadStatusLabel(status: string): string {
  switch (status) {
    case 'PendingUpload': return 'Chờ tải lên';
    case 'Uploaded':      return 'Đã tải lên';
    case 'Expired':       return 'Hết hạn';
    case 'Deleted':       return 'Đã xóa';
    default:              return status;
  }
}

function isImageMime(mime: string | null | undefined): boolean {
  return mime?.startsWith('image/') ?? false;
}

function EvidenceViewRow({ item }: { item: EvidenceItem }) {
  const [previewUrl, setPreviewUrl] = useState<string | null>(null);
  const [loadingPreview, setLoadingPreview] = useState(false);
  const [viewError, setViewError] = useState<string | null>(null);
  const canView = item.uploadStatus === 'Uploaded' && Boolean(item.evidenceId);

  useEffect(() => {
    if (!canView || !isImageMime(item.mimeType)) return undefined;

    let revoked = false;
    setLoadingPreview(true);
    setViewError(null);

    fetchEvidenceBlob(item.evidenceId)
      .then((blob) => {
        if (revoked) return;
        setPreviewUrl(URL.createObjectURL(blob));
      })
      .catch(() => {
        if (!revoked) setViewError('Không thể tải ảnh');
      })
      .finally(() => {
        if (!revoked) setLoadingPreview(false);
      });

    return () => {
      revoked = true;
      setPreviewUrl((url) => {
        if (url) URL.revokeObjectURL(url);
        return null;
      });
    };
  }, [canView, item.evidenceId, item.mimeType]);

  async function openEvidence() {
    if (!canView) return;
    setViewError(null);
    try {
      const blob = await fetchEvidenceBlob(item.evidenceId);
      const url = URL.createObjectURL(blob);
      window.open(url, '_blank', 'noopener,noreferrer');
      window.setTimeout(() => URL.revokeObjectURL(url), 60_000);
    } catch {
      setViewError('Không thể mở tệp');
    }
  }

  return (
    <li className="rounded border border-[#E8ECF1] p-3 space-y-2">
      <div className="flex items-center gap-2 text-sm">
        <Paperclip className="h-4 w-4 text-gray-400 shrink-0" />
        <span className="flex-1 truncate text-gray-700">{item.fileName}</span>
        <span className="text-xs text-gray-400 shrink-0">{uploadStatusLabel(item.uploadStatus)}</span>
        {canView && (
          <button
            type="button"
            onClick={() => void openEvidence()}
            className="inline-flex items-center gap-1 text-xs text-[#1E3A5F] hover:underline shrink-0"
          >
            <ExternalLink className="h-3 w-3" />
            Xem
          </button>
        )}
      </div>
      {loadingPreview && (
        <div className="h-40 animate-pulse rounded bg-[#F4F6F9]" />
      )}
      {previewUrl && (
        <button
          type="button"
          onClick={() => void openEvidence()}
          className="block w-full overflow-hidden rounded border border-[#D8DEE6] bg-[#F4F6F9]"
        >
          <img
            src={previewUrl}
            alt={item.fileName}
            className="max-h-64 w-full object-contain"
          />
        </button>
      )}
      {viewError && (
        <p className="text-xs text-red-600">{viewError}</p>
      )}
    </li>
  );
}

// ── Skeleton ──────────────────────────────────────────────────────────────────

function Skeleton() {
  return (
    <div className="space-y-4 animate-pulse">
      <div className="h-6 w-40 rounded bg-[#D8DEE6]" />
      <div className="h-4 w-64 rounded bg-[#D8DEE6]" />
      <div className="rounded-lg border border-[#D8DEE6] bg-white p-4 space-y-3">
        <div className="h-4 w-full rounded bg-[#D8DEE6]" />
        <div className="h-4 w-3/4 rounded bg-[#D8DEE6]" />
        <div className="h-4 w-1/2 rounded bg-[#D8DEE6]" />
      </div>
    </div>
  );
}

// ── Section wrapper ────────────────────────────────────────────────────────────

function Section({ title, children }: { title: string; children: React.ReactNode }) {
  return (
    <div className="rounded-lg border border-[#D8DEE6] bg-white">
      <div className="border-b border-[#D8DEE6] px-4 py-2.5">
        <h2 className="text-xs font-semibold uppercase tracking-wide text-gray-400">{title}</h2>
      </div>
      <div className="p-4">{children}</div>
    </div>
  );
}

// ── Component ─────────────────────────────────────────────────────────────────

export function CaseDetailPage() {
  const { caseCode } = useParams<{ caseCode: string }>();
  const navigate = useNavigate();
  const [detail, setDetail] = useState<CaseDetail | null>(null);
  const [locationLabel, setLocationLabel] = useState<string | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [notFound, setNotFound] = useState(false);

  useEffect(() => {
    if (!caseCode) return;
    setLoading(true);
    setError(null);
    setNotFound(false);
    setLocationLabel(null);
    getCaseDetail(caseCode)
      .then((d) => {
        setDetail(d);
        setLoading(false);
        void resolveLocationLabels(d.location.provinceCode, d.location.wardCode)
          .then(({ provinceName, wardName }) => {
            const parts = [d.location.addressText, wardName, provinceName].filter(Boolean);
            setLocationLabel(parts.length ? parts.join(', ') : '—');
          })
          .catch(() => {
            const parts = [d.location.addressText, d.location.wardCode, d.location.provinceCode]
              .filter(Boolean);
            setLocationLabel(parts.length ? parts.join(', ') : '—');
          });
      })
      .catch((err) => {
        if (err instanceof ApiError && err.status === 404) {
          setNotFound(true);
          setError('Không tìm thấy vụ việc hoặc bạn không có quyền xem.');
        } else {
          setError('Không thể tải thông tin vụ việc.');
        }
        setLoading(false);
      });
  }, [caseCode]);

  return (
    <div className="mx-auto max-w-lg space-y-4 px-4 py-6">
      {/* Back */}
      <Link
        to="/my-reports"
        className="inline-flex items-center gap-1.5 text-sm text-[#1E3A5F] hover:underline"
      >
        <ArrowLeft className="h-4 w-4" />
        Báo cáo của tôi
      </Link>

      {loading && <Skeleton />}

      {error && (
        <div className={`rounded-lg border p-4 text-sm ${notFound ? 'border-amber-200 bg-amber-50 text-amber-800' : 'border-red-200 bg-red-50 text-red-700'}`}>
          {error}
          <button
            type="button"
            onClick={() => navigate('/my-reports')}
            className="mt-2 block text-xs underline"
          >
            Quay lại danh sách
          </button>
        </div>
      )}

      {detail && (
        <>
          {/* Header */}
          <div className="flex items-start justify-between gap-3">
            <div>
              <p className="font-mono text-sm font-semibold text-[#1E3A5F]">{detail.caseCode}</p>
              <p className="mt-0.5 text-xs text-gray-400">{detail.message}</p>
            </div>
            <StatusBadge status={detail.publicStatus} />
          </div>

          {/* Description */}
          <Section title="Mô tả">
            <p className="text-sm text-gray-800 whitespace-pre-wrap">{detail.description}</p>
          </Section>

          {/* Dates */}
          <Section title="Thời gian">
            <div className="space-y-2 text-sm">
              <div className="flex items-center gap-2 text-gray-700">
                <Clock className="h-4 w-4 text-gray-400 shrink-0" />
                <span className="text-gray-400 w-36 shrink-0">Thời điểm xảy ra</span>
                <span>{formatDate(detail.occurredAt)}</span>
              </div>
              <div className="flex items-center gap-2 text-gray-700">
                <Calendar className="h-4 w-4 text-gray-400 shrink-0" />
                <span className="text-gray-400 w-36 shrink-0">Ngày gửi báo cáo</span>
                <span>{formatDate(detail.reportedAt)}</span>
              </div>
            </div>
          </Section>

          {/* Location */}
          <Section title="Địa điểm">
            <div className="flex items-start gap-2 text-sm text-gray-700">
              <MapPin className="h-4 w-4 text-gray-400 shrink-0 mt-0.5" />
              <span>
                {locationLabel ?? detail.location.addressText ?? '—'}
              </span>
            </div>
          </Section>

          {/* Timeline */}
          {detail.timeline.length > 0 && (
            <Section title="Tiến trình xử lý">
              <ol className="space-y-3">
                {detail.timeline.map((t, i) => (
                  <li key={i} className="flex items-start gap-3">
                    <div className="mt-1.5 h-2 w-2 rounded-full bg-[#1E3A5F] shrink-0" />
                    <div className="min-w-0">
                      <div className="flex items-center gap-2 flex-wrap">
                        <StatusBadge status={t.publicStatus} />
                        <span className="text-xs text-gray-400">{formatDate(t.changedAt)}</span>
                      </div>
                      {t.message && (
                        <p className="mt-0.5 text-xs text-gray-500">{t.message}</p>
                      )}
                    </div>
                  </li>
                ))}
              </ol>
            </Section>
          )}

          {/* Evidence */}
          {detail.evidenceSummary.totalFiles > 0 && (
            <Section title={`Bằng chứng (${detail.evidenceSummary.totalFiles})`}>
              <ul className="space-y-2">
                {detail.evidence.map((e) => (
                  <EvidenceViewRow key={e.evidenceId ?? e.fileName} item={e} />
                ))}
              </ul>
            </Section>
          )}
        </>
      )}
    </div>
  );
}
