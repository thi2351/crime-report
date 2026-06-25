import { useCallback, useEffect, useRef, useState } from 'react';
import { useNavigate, useParams } from 'react-router-dom';
import { ArrowLeft, MapPin, Calendar, Clock, Paperclip, ExternalLink, UserCheck, Upload, Loader2, AlertCircle } from 'lucide-react';
import { getAccessTokenSubject as getUserIdFromJwt } from '@/features/auth/jwtUtils';
import { getStoredUser } from '@/features/auth/authStorage';
import { getInternalCaseDetail, listInvestigationUnits, changeInternalCaseStatus, initiateCaseRouting, getRoutingTargetUnits, type InternalCaseDetail, type InternalEvidenceItem, type PoliceUnitSummary, type RoutingTargetOption } from '@/features/internal/api/internalCaseApi';
import { initiateInternalEvidenceUpload, uploadInternalEvidenceContent } from '@/features/internal/api/internalEvidenceApi';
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
    'Chế độ xem nội bộ — các thao tác quản trị nâng cao sẽ có ở Epic 10.',
  transferSectionTitle: 'Chuyển sang điều tra',
  transferUnitLabel: 'Đơn vị điều tra',
  transferConfirm: 'Xác nhận chuyển',
  transferSuccess: 'Đã chuyển vụ việc sang điều tra',
  transferError: 'Không thể chuyển vụ việc. Thử lại.',
  transferNotAssigned: 'Chỉ cán bộ được gán mới có thể chuyển vụ việc này.',
  transferLoadingUnits: 'Đang tải danh sách đơn vị...',
  transferSelectUnit: 'Chọn đơn vị điều tra',
  routingSectionTitle: 'Điều chỉnh phạm vi',
  routingUnitLabel: 'Chuyển sang đơn vị',
  routingReasonLabel: 'Lý do',
  routingSubmit: 'Gửi yêu cầu',
  routingTargetTransfer: 'Chuyển đơn vị',
  routingTargetEscalate: 'Chuyển cấp tỉnh',
  routingSuccess: 'Đã gửi yêu cầu điều chỉnh phạm vi',
  routingError: 'Không thể gửi yêu cầu. Thử lại.',
  routingLoadingUnits: 'Đang tải danh sách đơn vị...',
  viewEvidence: 'Xem',
  imageLoadError: 'Không thể tải ảnh',
  fileOpenError: 'Không thể mở tệp',
  uploadSectionTitle: 'Tải bằng chứng',
  shareWithReporter: 'Chia sẻ với người báo cáo',
  uploadButton: 'Tải lên',
  uploadSuccess: 'Đã tải bằng chứng lên',
  uploadError: 'Tải bằng chứng thất bại. Thử lại.',
  visibilityInternal: 'Nội bộ',
  visibilityShared: 'Chia sẻ với dân',
  pickFiles: 'Chọn tệp',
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

function visibilityLabel(item: InternalEvidenceItem): string {
  return item.visibleToCitizen ? COPY.visibilityShared : COPY.visibilityInternal;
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
        <span className="text-xs text-gray-500 shrink-0 rounded bg-gray-100 px-1.5 py-0.5">
          {visibilityLabel(item)}
        </span>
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

function canUploadEvidence(detail: InternalCaseDetail, currentUserId: string | null): boolean {
  if (!currentUserId || !detail.assignedOfficerId) return false;
  if (detail.assignedOfficerId !== currentUserId) return false;
  if (detail.status !== 'NEW' && detail.status !== 'VERIFYING') return false;
  return getStoredUser()?.permissions?.includes('evidence:upload_assigned') ?? false;
}

function canTransferToInvestigation(detail: InternalCaseDetail, currentUserId: string | null): boolean {
  if (!currentUserId || !detail.assignedOfficerId) return false;
  if (detail.assignedOfficerId !== currentUserId) return false;
  if (detail.status !== 'VERIFYING') return false;
  return getStoredUser()?.permissions?.includes('report_case:change_status') ?? false;
}

function canAdjustRouting(detail: InternalCaseDetail, currentUserId: string | null): boolean {
  if (!currentUserId || !detail.assignedOfficerId) return false;
  if (detail.assignedOfficerId !== currentUserId) return false;
  if (detail.status === 'WAITING_FOR_TRANSFER') return false;
  if (detail.status !== 'VERIFYING' && detail.status !== 'TRANSFERRED_TO_INVESTIGATION') return false;
  return getStoredUser()?.permissions?.includes('report_case:change_status') ?? false;
}

function RoutingAdjustmentPanel({
  caseId,
  detail,
  onRouted,
}: {
  caseId: string;
  detail: InternalCaseDetail;
  onRouted: () => void;
}) {
  const [targets, setTargets] = useState<RoutingTargetOption[]>([]);
  const [unitsLoading, setUnitsLoading] = useState(true);
  const [targetUnitId, setTargetUnitId] = useState('');
  const [reason, setReason] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [success, setSuccess] = useState<string | null>(null);

  useEffect(() => {
    let cancelled = false;
    setUnitsLoading(true);
    getRoutingTargetUnits(caseId)
      .then((response) => {
        if (!cancelled) {
          setTargets(response.targets);
          if (response.targets.length > 0) {
            setTargetUnitId(response.targets[0].unit.id);
          }
        }
      })
      .catch(() => {
        if (!cancelled) setError(COPY.routingError);
      })
      .finally(() => {
        if (!cancelled) setUnitsLoading(false);
      });
    return () => {
      cancelled = true;
    };
  }, [caseId]);

  const selectedTarget = targets.find((t) => t.unit.id === targetUnitId);

  async function submit() {
    if (submitting || !targetUnitId) return;
    setError(null);
    setSuccess(null);
    setSubmitting(true);
    try {
      await initiateCaseRouting(caseId, {
        targetUnitId,
        reason:
          reason.trim()
          || (selectedTarget?.routingType === 'ESCALATE'
            ? COPY.routingTargetEscalate
            : COPY.routingTargetTransfer),
        version: detail.version,
      });
      setSuccess(COPY.routingSuccess);
      onRouted();
    } catch (err) {
      if (err instanceof ApiError && err.status === 403) {
        setError(COPY.transferNotAssigned);
      } else {
        setError(COPY.routingError);
      }
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <section className="rounded-lg border border-[#D8DEE6] bg-white p-4 space-y-3">
      <h2 className="text-sm font-semibold text-[#1E3A5F]">{COPY.routingSectionTitle}</h2>
      <label className="block text-sm space-y-1">
        <span className="text-gray-600">{COPY.routingReasonLabel}</span>
        <textarea
          value={reason}
          onChange={(e) => setReason(e.target.value)}
          rows={2}
          className="w-full rounded border border-[#D8DEE6] px-3 py-2 text-sm"
          disabled={submitting}
        />
      </label>
      {unitsLoading ? (
        <p className="text-sm text-gray-500">{COPY.routingLoadingUnits}</p>
      ) : (
        <label className="block text-sm space-y-1">
          <span className="text-gray-600">{COPY.routingUnitLabel}</span>
          <select
            value={targetUnitId}
            onChange={(e) => setTargetUnitId(e.target.value)}
            disabled={submitting || targets.length === 0}
            className="w-full rounded border border-[#D8DEE6] px-3 py-2 text-sm"
          >
            {targets.length === 0 && <option value="">—</option>}
            {targets.map((target) => (
              <option key={target.unit.id} value={target.unit.id}>
                {target.unit.name}
                {target.routingType === 'ESCALATE' ? ` (${COPY.routingTargetEscalate})` : ''}
              </option>
            ))}
          </select>
        </label>
      )}
      <div className="flex flex-wrap gap-2">
        <button
          type="button"
          onClick={() => void submit()}
          disabled={submitting || unitsLoading || !targetUnitId}
          className="inline-flex items-center gap-2 rounded bg-[#1E3A5F] px-3 py-2 text-sm text-white hover:bg-[#152d4a] disabled:opacity-50"
        >
          {submitting ? <Loader2 className="h-4 w-4 animate-spin" /> : null}
          {COPY.routingSubmit}
        </button>
      </div>
      {success && <p className="text-sm text-green-700">{success}</p>}
      {error && (
        <p className="text-sm text-red-600 flex items-center gap-1">
          <AlertCircle className="h-4 w-4 shrink-0" />
          {error}
        </p>
      )}
    </section>
  );
}

function TransferToInvestigationPanel({
  caseId,
  detail,
  onTransferred,
}: {
  caseId: string;
  detail: InternalCaseDetail;
  onTransferred: () => void;
}) {
  const [units, setUnits] = useState<PoliceUnitSummary[]>([]);
  const [unitsLoading, setUnitsLoading] = useState(true);
  const [selectedUnitId, setSelectedUnitId] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [success, setSuccess] = useState<string | null>(null);

  useEffect(() => {
    let cancelled = false;
    setUnitsLoading(true);
    listInvestigationUnits({
      provinceCode: detail.location.provinceCode,
      wardCode: detail.location.wardCode,
    })
      .then((list) => {
        if (!cancelled) {
          setUnits(list);
          if (list.length > 0) setSelectedUnitId(list[0].id);
        }
      })
      .catch(() => {
        if (!cancelled) setError(COPY.transferError);
      })
      .finally(() => {
        if (!cancelled) setUnitsLoading(false);
      });
    return () => {
      cancelled = true;
    };
  }, [detail.location.provinceCode, detail.location.wardCode]);

  async function handleTransfer() {
    if (!selectedUnitId || submitting) return;
    setError(null);
    setSuccess(null);
    setSubmitting(true);
    try {
      await changeInternalCaseStatus(caseId, {
        toStatus: 'TRANSFERRED_TO_INVESTIGATION',
        assignedUnitId: selectedUnitId,
        reason: 'Chuyển sang điều tra',
        version: detail.version,
      });
      setSuccess(COPY.transferSuccess);
      onTransferred();
    } catch (err) {
      if (err instanceof ApiError && err.status === 403) {
        setError(COPY.transferNotAssigned);
      } else {
        setError(COPY.transferError);
      }
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <section className="rounded-lg border border-[#D8DEE6] bg-white p-4 space-y-3">
      <h2 className="text-sm font-semibold text-[#1E3A5F]">{COPY.transferSectionTitle}</h2>
      {unitsLoading ? (
        <p className="text-sm text-gray-500">{COPY.transferLoadingUnits}</p>
      ) : (
        <label className="block text-sm space-y-1">
          <span className="text-gray-600">{COPY.transferUnitLabel}</span>
          <select
            value={selectedUnitId}
            onChange={(e) => setSelectedUnitId(e.target.value)}
            disabled={submitting || units.length === 0}
            className="w-full rounded border border-[#D8DEE6] px-3 py-2 text-sm"
          >
            {units.length === 0 && <option value="">{COPY.transferSelectUnit}</option>}
            {units.map((u) => (
              <option key={u.id} value={u.id}>
                {u.name} ({u.code})
              </option>
            ))}
          </select>
        </label>
      )}
      <button
        type="button"
        onClick={() => void handleTransfer()}
        disabled={submitting || unitsLoading || !selectedUnitId}
        className="inline-flex items-center gap-2 rounded bg-[#1E3A5F] px-3 py-2 text-sm text-white hover:bg-[#152d4a] disabled:opacity-50"
      >
        {submitting ? <Loader2 className="h-4 w-4 animate-spin" /> : null}
        {COPY.transferConfirm}
      </button>
      {success && <p className="text-sm text-green-700">{success}</p>}
      {error && (
        <p className="text-sm text-red-600 flex items-center gap-1">
          <AlertCircle className="h-4 w-4 shrink-0" />
          {error}
        </p>
      )}
    </section>
  );
}

function InternalEvidenceUploadPanel({
  caseId,
  visibleToCitizen,
  onVisibleToCitizenChange,
  onUploaded,
}: {
  caseId: string;
  visibleToCitizen: boolean;
  onVisibleToCitizenChange: (value: boolean) => void;
  onUploaded: () => void;
}) {
  const fileInputRef = useRef<HTMLInputElement>(null);
  const [uploading, setUploading] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [success, setSuccess] = useState<string | null>(null);

  async function handleFiles(files: FileList | null) {
    if (!files || files.length === 0 || uploading) return;
    setError(null);
    setSuccess(null);
    setUploading(true);
    try {
      const fileArray = Array.from(files);
      const initiate = await initiateInternalEvidenceUpload(
        caseId,
        visibleToCitizen,
        fileArray.map((f) => ({
          fileName: f.name,
          mimeType: f.type || 'application/octet-stream',
          fileSize: f.size,
        })),
      );
      for (let i = 0; i < fileArray.length; i++) {
        const slot = initiate.uploadUrls[i];
        if (!slot) continue;
        await uploadInternalEvidenceContent(slot.uploadUrl, fileArray[i], slot.evidenceId);
      }
      setSuccess(COPY.uploadSuccess);
      if (fileInputRef.current) fileInputRef.current.value = '';
      onUploaded();
    } catch {
      setError(COPY.uploadError);
    } finally {
      setUploading(false);
    }
  }

  return (
    <section className="rounded-lg border border-[#D8DEE6] bg-white p-4 space-y-3">
      <h2 className="text-sm font-semibold text-[#1E3A5F] flex items-center gap-2">
        <Upload className="h-4 w-4" />
        {COPY.uploadSectionTitle}
      </h2>
      <label className="flex items-center gap-2 text-sm text-gray-700 cursor-pointer">
        <input
          type="checkbox"
          checked={visibleToCitizen}
          onChange={(e) => onVisibleToCitizenChange(e.target.checked)}
          disabled={uploading}
          className="rounded border-gray-300"
        />
        {COPY.shareWithReporter}
      </label>
      <div className="flex flex-wrap items-center gap-2">
        <input
          ref={fileInputRef}
          type="file"
          multiple
          className="hidden"
          onChange={(e) => void handleFiles(e.target.files)}
        />
        <button
          type="button"
          disabled={uploading}
          onClick={() => fileInputRef.current?.click()}
          className="inline-flex items-center gap-2 rounded bg-[#1E3A5F] px-3 py-2 text-sm text-white hover:bg-[#152d4a] disabled:opacity-50"
        >
          {uploading ? <Loader2 className="h-4 w-4 animate-spin" /> : <Upload className="h-4 w-4" />}
          {uploading ? COPY.uploadButton + '…' : COPY.pickFiles}
        </button>
      </div>
      {success && <p className="text-sm text-green-700">{success}</p>}
      {error && (
        <p className="text-sm text-red-600 flex items-center gap-1">
          <AlertCircle className="h-4 w-4 shrink-0" />
          {error}
        </p>
      )}
    </section>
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
  const [shareWithReporter, setShareWithReporter] = useState(false);

  const loadDetail = useCallback((id: string) => {
    setLoading(true);
    setError(null);
    return getInternalCaseDetail(id)
      .then((d) => {
        setDetail(d);
        setLoading(false);
      })
      .catch((err) => {
        if (err instanceof ApiError && err.status === 403) {
          setError(COPY.forbidden);
        } else if (err instanceof ApiError && err.status === 404) {
          setError(COPY.notFound);
        } else {
          setError(COPY.loadError);
        }
        setLoading(false);
      });
  }, []);

  useEffect(() => {
    if (!caseId) return;
    void loadDetail(caseId);
  }, [caseId, loadDetail]);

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

      {caseId && canAdjustRouting(detail, currentUserId) && (
        <RoutingAdjustmentPanel
          caseId={caseId}
          detail={detail}
          onRouted={() => navigate('/internal/cases')}
        />
      )}

      {caseId && canTransferToInvestigation(detail, currentUserId) && (
        <TransferToInvestigationPanel
          caseId={caseId}
          detail={detail}
          onTransferred={() => void loadDetail(caseId)}
        />
      )}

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

      {caseId && detail && canUploadEvidence(detail, currentUserId) && (
        <InternalEvidenceUploadPanel
          caseId={caseId}
          visibleToCitizen={shareWithReporter}
          onVisibleToCitizenChange={setShareWithReporter}
          onUploaded={() => void loadDetail(caseId)}
        />
      )}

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
