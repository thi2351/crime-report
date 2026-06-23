import { useEffect, useState } from 'react';
import { useNavigate, useParams } from 'react-router-dom';
import { ArrowLeft, MapPin, Calendar, Clock, Paperclip, ExternalLink, UserCheck } from 'lucide-react';
import { getAccessTokenSubject as getUserIdFromJwt } from '@/features/auth/jwtUtils';
import { getInternalCaseDetail, type InternalCaseDetail, type InternalEvidenceItem } from '@/features/internal/api/internalCaseApi';
import { fetchEvidenceBlob } from '@/features/evidence/api/evidenceApi';
import { resolveLocationLabels } from '@/features/report-case/api/locationApi';
import {
  formatInternalDate,
  formatCaseAssignment,
  internalStatusLabel,
  internalStatusVariant,
  INTERNAL_BADGE_CLASSES,
  urgencyLabel,
} from '@/features/internal/internalCaseUi';
import { ApiError } from '@/shared/api/types';

const COPY = {
  backToQueue: 'Quay lại hàng đợi',
  queueTitle: 'Hàng đợi vụ việc',
  forbidden: 'Bạn không có quyền xem vụ việc này.',
  loadError: 'Không thể tải chi tiết vụ việc.',
  notFound: 'Không tìm thấy vụ việc.',
  assignmentTitle: 'Phân công',
  assignmentEmpty: 'Chưa có cán bộ được gán vụ việc này.',
  assignedOfficer: 'Cán bộ phụ trách',
  assignedUnit: 'Đơn vị',
  category: 'Danh mục',
  urgency: 'Mức độ khẩn',
  reportedAt: 'Tiếp nhận',
  occurredAt: 'Xảy ra',
  description: 'Mô tả',
  locationLoading: 'Đang tải địa điểm...',
  happeningNow: 'Đang diễn ra',
  hasWeapon: 'Có vũ khí',
  hasInjuredPeople: 'Có người bị thương',
  evidenceTitle: 'Bằng chứng',
  statusHistoryTitle: 'Lịch sử trạng thái',
  internalModeNote:
    'Chế độ xem nội bộ — thao tác xử lý (xác minh, chuyển điều tra) sẽ có ở Epic 10.',
  viewEvidence: 'Xem',
  imageLoadError: 'Không thể tải ảnh',
  fileOpenError: 'Không thể mở tệp',
} as const;

const UPLOAD_STATUS_LABELS: Record<string, string> = {
  PendingUpload: 'Chờ tải lên',
  Uploaded: 'Đã tải lên',
  Expired: 'Hết hạn',
  Deleted: 'Đã xóa',
};

function StatusBadge({ status }: { status: string }) {
  const variant = internalStatusVariant(status);
  return (
    <span
      className={`inline-flex items-center rounded px-2 py-0.5 text-xs font-medium ${INTERNAL_BADGE_CLASSES[variant]}`}
    >
      {internalStatusLabel(status)}
    </span>
  );
}

function uploadStatusLabel(status: string): string {
  return UPLOAD_STATUS_LABELS[status] ?? status;
}

function isImageMime(mime: string | null | undefined): boolean {
  return mime?.startsWith('image/') ?? false;
}

function InternalEvidenceViewRow({ item }: { item: InternalEvidenceItem }) {
  const [previewUrl, setPreviewUrl] = useState<string | null>(null);
  const [loadingPreview, setLoadingPreview] = useState(false);
  const [viewError, setViewError] = useState<string | null>(null);
  const canView = item.uploadStatus === 'Uploaded';

  useEffect(() => {
    return () => {
      if (previewUrl) URL.revokeObjectURL(previewUrl);
    };
  }, [previewUrl]);

  async function openEvidence() {
    if (!canView || loadingPreview) return;
    setViewError(null);
    setLoadingPreview(true);
    try {
      const blob = await fetchEvidenceBlob(item.id, { audience: 'internal' });
      if (isImageMime(item.mimeType)) {
        setPreviewUrl((prev) => {
          if (prev) URL.revokeObjectURL(prev);
          return URL.createObjectURL(blob);
        });
      } else {
        const url = URL.createObjectURL(blob);
        window.open(url, '_blank', 'noopener,noreferrer');
        window.setTimeout(() => URL.revokeObjectURL(url), 60_000);
      }
    } catch {
      setViewError(COPY.fileOpenError);
    } finally {
      setLoadingPreview(false);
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
            {COPY.viewEvidence}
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
      {viewError && <p className="text-xs text-red-600">{viewError}</p>}
    </li>
  );
}

export function InternalCaseDetailPage() {
  const { caseId } = useParams<{ caseId: string }>();
  const navigate = useNavigate();
  const currentUserId = getUserIdFromJwt();
  const [detail, setDetail] = useState<InternalCaseDetail | null>(null);
  const [locationLabel, setLocationLabel] = useState<string | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    if (!caseId) return;
    let cancelled = false;
    setLoading(true);
    setError(null);
    getInternalCaseDetail(caseId)
      .then((d) => {
        if (!cancelled) {
          setDetail(d);
          setLoading(false);
        }
      })
      .catch((err) => {
        if (!cancelled) {
          setError(err instanceof ApiError && err.status === 403
            ? COPY.forbidden
            : COPY.loadError);
          setLoading(false);
        }
      });
    return () => {
      cancelled = true;
    };
  }, [caseId]);

  useEffect(() => {
    if (!detail?.location.provinceCode || !detail.location.wardCode) {
      setLocationLabel(null);
      return;
    }
    let cancelled = false;
    resolveLocationLabels(detail.location.provinceCode, detail.location.wardCode)
      .then((labels) => {
        if (!cancelled) {
          setLocationLabel(`${labels.wardName}, ${labels.provinceName}`);
        }
      })
      .catch(() => {
        if (!cancelled) {
          setLocationLabel(`${detail.location.wardCode}, ${detail.location.provinceCode}`);
        }
      });
    return () => {
      cancelled = true;
    };
  }, [detail]);

  if (loading) {
    return (
      <div className="mx-auto max-w-3xl px-4 py-8 animate-pulse space-y-4">
        <div className="h-6 w-48 rounded bg-[#D8DEE6]" />
        <div className="h-32 rounded bg-[#D8DEE6]" />
      </div>
    );
  }

  if (error || !detail) {
    return (
      <div className="mx-auto max-w-3xl px-4 py-8">
        <button
          type="button"
          onClick={() => navigate('/internal/cases')}
          className="mb-4 flex items-center gap-1 text-sm text-[#1E3A5F] hover:underline"
        >
          <ArrowLeft className="h-4 w-4" />
          {COPY.backToQueue}
        </button>
        <p className="text-red-600">{error ?? COPY.notFound}</p>
      </div>
    );
  }

  const assignment = formatCaseAssignment(
    detail.assignedOfficerId,
    detail.assignedOfficerUsername,
    detail.assignedUnitName,
    currentUserId,
  );

  return (
    <div className="mx-auto max-w-3xl px-4 py-6 space-y-6">
      <button
        type="button"
        onClick={() => navigate('/internal/cases')}
        className="flex items-center gap-1 text-sm text-[#1E3A5F] hover:underline"
      >
        <ArrowLeft className="h-4 w-4" />
        {COPY.queueTitle}
      </button>

      <div className="flex flex-wrap items-center gap-2">
        <h1 className="font-mono text-lg font-semibold text-[#1E3A5F]">{detail.caseCode}</h1>
        <StatusBadge status={detail.status} />
      </div>

      <section className="rounded-lg border border-[#D8DEE6] bg-white p-4">
        <h2 className="text-sm font-semibold text-[#1E3A5F] flex items-center gap-2 mb-3">
          <UserCheck className="h-4 w-4" />
          {COPY.assignmentTitle}
        </h2>
        {assignment.isUnassigned ? (
          <p className="text-sm text-amber-700">{COPY.assignmentEmpty}</p>
        ) : (
          <dl className="grid gap-3 sm:grid-cols-2 text-sm">
            <div>
              <dt className="text-gray-500">{COPY.assignedOfficer}</dt>
              <dd className="font-medium">
                {assignment.officerLabel}
                {assignment.isMine && detail.assignedOfficerUsername && (
                  <span className="text-gray-500 font-normal"> ({detail.assignedOfficerUsername})</span>
                )}
              </dd>
            </div>
            {assignment.unitLabel && (
              <div>
                <dt className="text-gray-500">{COPY.assignedUnit}</dt>
                <dd className="font-medium">{assignment.unitLabel}</dd>
              </div>
            )}
          </dl>
        )}
      </section>

      <div className="rounded-lg border border-[#D8DEE6] bg-white p-4 space-y-3">
        <div className="grid gap-3 sm:grid-cols-2 text-sm">
          <div>
            <span className="text-gray-500">{COPY.category}</span>
            <p className="font-medium">{detail.categoryName}</p>
          </div>
          <div>
            <span className="text-gray-500">{COPY.urgency}</span>
            <p className="font-medium">{urgencyLabel(detail.urgencyLevel)}</p>
          </div>
          <div>
            <span className="text-gray-500">{COPY.reportedAt}</span>
            <p className="font-medium flex items-center gap-1">
              <Calendar className="h-3.5 w-3.5" />
              {formatInternalDate(detail.reportedAt)}
            </p>
          </div>
          {detail.occurredAt && (
            <div>
              <span className="text-gray-500">{COPY.occurredAt}</span>
              <p className="font-medium flex items-center gap-1">
                <Clock className="h-3.5 w-3.5" />
                {formatInternalDate(detail.occurredAt)}
              </p>
            </div>
          )}
        </div>

        {(detail.hasWeapon || detail.isHappeningNow || detail.hasInjuredPeople) && (
          <div className="flex flex-wrap gap-2 pt-1">
            {detail.isHappeningNow && (
              <span className="text-xs font-medium text-red-700 bg-red-50 px-2 py-1 rounded">
                {COPY.happeningNow}
              </span>
            )}
            {detail.hasWeapon && (
              <span className="text-xs font-medium text-amber-800 bg-amber-50 px-2 py-1 rounded">
                {COPY.hasWeapon}
              </span>
            )}
            {detail.hasInjuredPeople && (
              <span className="text-xs font-medium text-amber-800 bg-amber-50 px-2 py-1 rounded">
                {COPY.hasInjuredPeople}
              </span>
            )}
          </div>
        )}

        <div>
          <span className="text-sm text-gray-500">{COPY.description}</span>
          <p className="mt-1 text-sm text-gray-800 whitespace-pre-wrap">{detail.description}</p>
        </div>

        <div className="flex items-start gap-2 text-sm">
          <MapPin className="h-4 w-4 text-gray-400 shrink-0 mt-0.5" />
          <div>
            <p>{locationLabel ?? COPY.locationLoading}</p>
            {detail.location.addressText && (
              <p className="text-gray-600">{detail.location.addressText}</p>
            )}
          </div>
        </div>
      </div>

      {detail.evidence.length > 0 && (
        <section className="rounded-lg border border-[#D8DEE6] bg-white p-4">
          <h2 className="text-sm font-semibold text-[#1E3A5F] flex items-center gap-2 mb-3">
            <Paperclip className="h-4 w-4" />
            {COPY.evidenceTitle} ({detail.evidenceSummary.uploaded}/{detail.evidenceSummary.totalFiles})
          </h2>
          <ul className="space-y-2 text-sm">
            {detail.evidence.map((e) => (
              <InternalEvidenceViewRow key={e.id} item={e} />
            ))}
          </ul>
        </section>
      )}

      {detail.statusHistory.length > 0 && (
        <section className="rounded-lg border border-[#D8DEE6] bg-white p-4">
          <h2 className="text-sm font-semibold text-[#1E3A5F] mb-3">{COPY.statusHistoryTitle}</h2>
          <ul className="space-y-2 text-sm">
            {detail.statusHistory.map((h, i) => (
              <li key={`${h.changedAt}-${i}`} className="flex flex-wrap gap-x-2 text-gray-700">
                <span>{formatInternalDate(h.changedAt)}</span>
                <span>·</span>
                <span>
                  {h.fromStatus ? `${internalStatusLabel(h.fromStatus)} → ` : ''}
                  {internalStatusLabel(h.toStatus)}
                </span>
                {h.reason && <span className="text-gray-500">({h.reason})</span>}
              </li>
            ))}
          </ul>
        </section>
      )}

      <p className="text-xs text-gray-400 text-center">
        {COPY.internalModeNote}
      </p>
    </div>
  );
}
