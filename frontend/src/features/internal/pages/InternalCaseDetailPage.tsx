import { useCallback, useEffect, useRef, useState } from 'react';
import { useNavigate, useParams } from 'react-router-dom';
import { ArrowLeft, MapPin, Paperclip, ExternalLink, Upload, Loader2, AlertCircle } from 'lucide-react';
import { getAccessTokenSubject as getUserIdFromJwt } from '@/features/auth/jwtUtils';
import { getStoredUser } from '@/features/auth/authStorage';
import { getInternalCaseDetail, listInvestigationTargetUnits, changeInternalCaseStatus, initiateCaseRouting, getRoutingTargetUnits, type InternalCaseDetail, type InternalEvidenceItem, type PoliceUnitSummary, type RoutingTargetOption } from '@/features/internal/api/internalCaseApi';
import { initiateInternalEvidenceUpload, uploadInternalEvidenceContent } from '@/features/internal/api/internalEvidenceApi';
import { fetchEvidenceBlob } from '@/features/evidence/api/evidenceApi';
import { resolveLocationLabels } from '@/features/report-case/api/locationApi';
import {
  formatInternalDate,
  formatCaseAssignment,
  internalStatusLabel,
  internalStatusTinted,
  TintedStatusBadge,
  urgencyLabel,
  urgencyTinted,
} from '@/features/internal/internalCaseUi';
import { caseEventIcon, formatDetailValue } from '@/features/internal/caseEventViewUi';
import { SectionLabel } from '@/shared/components/SectionLabel';
import { UserAvatar } from '@/shared/components/UserAvatar';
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
  activityLogTitle: 'Lịch sử hồ sơ',
  internalModeNote:
    'Chế độ xem nội bộ — các thao tác quản trị nâng cao sẽ có ở Epic 10.',
  transferSectionTitle: 'Chuyển sang điều tra',
  transferSectionHelp: 'Kết thúc xác minh, chuyển sang điều tra viên.',
  transferUnitLabel: 'Đơn vị điều tra',
  transferConfirm: 'Xác nhận chuyển',
  transferSuccess: 'Đã chuyển vụ việc sang điều tra',
  transferError: 'Không thể chuyển vụ việc. Thử lại.',
  transferNoInvestigatorAtUnit: 'Đơn vị đã chọn không có điều tra viên trực.',
  transferNoUnitsAvailable:
    'Không có đơn vị nào trong tỉnh có điều tra viên trực — không thể chuyển sang điều tra lúc này.',
  transferNotAssigned: 'Chỉ cán bộ được gán mới có thể chuyển vụ việc này.',
  transferWrongOfficer:
    'Vụ việc đang gán cho {officer}.',
  transferAlreadyDone: 'Vụ việc đã chuyển sang điều tra — không thể chuyển lại ở bước xác minh.',
  transferNeedsVerifying: 'Chỉ chuyển được khi vụ việc đang ở trạng thái Đang xác minh.',
  transferLoadingUnits: 'Đang tải danh sách đơn vị...',
  transferSelectUnit: 'Chọn đơn vị điều tra',
  routingSectionTitle: 'Điều chỉnh đơn vị phụ trách',
  routingSectionHelp: 'Sai địa bàn hoặc cần cấp tỉnh tiếp nhận — đơn vị đích phải xác nhận.',
  routingUnitLabel: 'Chuyển sang đơn vị',
  routingReasonLabel: 'Lý do',
  routingSubmit: 'Gửi yêu cầu',
  routingTargetTransfer: 'Chuyển đơn vị',
  routingTargetEscalate: 'Chuyển cấp tỉnh',
  routingSuccess: 'Đã gửi yêu cầu điều chỉnh phạm vi',
  routingError: 'Không thể gửi yêu cầu. Thử lại.',
  routingLoadingUnits: 'Đang tải danh sách đơn vị...',
  viewEvidence: 'Xem',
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
  return <TintedStatusBadge badge={internalStatusTinted(status)} />;
}

function uploadStatusLabel(status: string): string {
  return UPLOAD_STATUS_LABELS[status] ?? status;
}

function visibilityLabel(item: InternalEvidenceItem): string {
  return item.visibleToCitizen ? COPY.visibilityShared : COPY.visibilityInternal;
}

function InternalEvidenceViewRow({ item }: { item: InternalEvidenceItem }) {
  const [loadingPreview, setLoadingPreview] = useState(false);
  const [viewError, setViewError] = useState<string | null>(null);
  const canView = item.uploadStatus === 'Uploaded';

  async function openEvidence() {
    if (!canView || loadingPreview) return;
    setViewError(null);
    setLoadingPreview(true);
    try {
      const blob = await fetchEvidenceBlob(item.id, { audience: 'internal' });
      const url = URL.createObjectURL(blob);
      window.open(url, '_blank', 'noopener,noreferrer');
      window.setTimeout(() => URL.revokeObjectURL(url), 60_000);
    } catch {
      setViewError(COPY.fileOpenError);
    } finally {
      setLoadingPreview(false);
    }
  }

  return (
    <li className="rounded-md border border-border bg-canvas p-3 space-y-2">
      <div className="flex items-center gap-2 text-sm">
        <Paperclip className="h-4 w-4 text-muted-foreground shrink-0" />
        <span className="flex-1 truncate text-foreground/80">{item.fileName}</span>
        <span className="text-xs text-muted-foreground shrink-0">{uploadStatusLabel(item.uploadStatus)}</span>
        <span className="text-xs text-muted-foreground shrink-0 rounded border border-border bg-card px-1.5 py-0.5">
          {visibilityLabel(item)}
        </span>
        {canView && (
          <button
            type="button"
            onClick={() => void openEvidence()}
            disabled={loadingPreview}
            className="inline-flex items-center gap-1 text-xs text-primary hover:underline shrink-0 disabled:opacity-50"
          >
            {loadingPreview ? (
              <Loader2 className="h-3 w-3 animate-spin" />
            ) : (
              <ExternalLink className="h-3 w-3" />
            )}
            {COPY.viewEvidence}
          </button>
        )}
      </div>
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

function transferBlockedHint(detail: InternalCaseDetail, currentUserId: string | null): string | null {
  if (detail.status === 'TRANSFERRED_TO_INVESTIGATION') {
    return COPY.transferAlreadyDone;
  }
  if (detail.status !== 'VERIFYING') {
    return null;
  }
  if (!detail.assignedOfficerId || !currentUserId) {
    return null;
  }
  if (detail.assignedOfficerId !== currentUserId) {
    const officer = detail.assignedOfficerUsername ?? 'cán bộ được gán';
    return COPY.transferWrongOfficer.replace('{officer}', officer);
  }
  return null;
}

function canAdjustRouting(detail: InternalCaseDetail, currentUserId: string | null): boolean {
  if (!currentUserId || !detail.assignedOfficerId) return false;
  if (detail.assignedOfficerId !== currentUserId) return false;
  if (detail.status === 'WAITING_FOR_TRANSFER') return false;
  if (detail.status !== 'VERIFYING' && detail.status !== 'TRANSFERRED_TO_INVESTIGATION') return false;
  return getStoredUser()?.permissions?.includes('report_case:reroute') ?? false;
}

function apiProblemMessage(err: ApiError): string | null {
  const fromErrors = err.problem.errors?.find((e) => e.message)?.message;
  if (fromErrors) return fromErrors;
  if (err.problem.detail) return err.problem.detail;
  return null;
}

function transferErrorMessage(err: unknown): string {
  if (err instanceof ApiError) {
    const message = apiProblemMessage(err);
    if (message) return message;
  }
  return COPY.transferError;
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
      setError(err instanceof ApiError ? (apiProblemMessage(err) ?? COPY.routingError) : COPY.routingError);
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <section className="rounded-lg border border-border bg-card p-4 space-y-3">
      <SectionLabel>{COPY.routingSectionTitle}</SectionLabel>
      <p className="text-xs text-muted-foreground">{COPY.routingSectionHelp}</p>
      <label className="block text-sm space-y-1">
        <span className="text-muted-foreground">{COPY.routingReasonLabel}</span>
        <textarea
          value={reason}
          onChange={(e) => setReason(e.target.value)}
          rows={2}
          className="w-full rounded border border-input bg-canvas px-3 py-2 text-sm"
          disabled={submitting}
        />
      </label>
      {unitsLoading ? (
        <p className="text-sm text-muted-foreground">{COPY.routingLoadingUnits}</p>
      ) : (
        <label className="block text-sm space-y-1">
          <span className="text-muted-foreground">{COPY.routingUnitLabel}</span>
          <select
            value={targetUnitId}
            onChange={(e) => setTargetUnitId(e.target.value)}
            disabled={submitting || targets.length === 0}
            className="w-full rounded border border-input bg-canvas px-3 py-2 text-sm"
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
          className="inline-flex items-center gap-2 rounded bg-primary px-3 py-2 text-sm text-primary-foreground hover:bg-primary/90 disabled:opacity-50"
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
  const [unitsLoadError, setUnitsLoadError] = useState<string | null>(null);
  const [selectedUnitId, setSelectedUnitId] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [success, setSuccess] = useState<string | null>(null);

  useEffect(() => {
    let cancelled = false;
    setUnitsLoading(true);
    setUnitsLoadError(null);
    listInvestigationTargetUnits(caseId)
      .then((list) => {
        if (!cancelled) {
          setUnits(list);
          if (list.length > 0) setSelectedUnitId(list[0].id);
        }
      })
      .catch((err) => {
        if (!cancelled) {
          setUnitsLoadError(
            err instanceof ApiError ? (apiProblemMessage(err) ?? COPY.transferError) : COPY.transferError,
          );
        }
      })
      .finally(() => {
        if (!cancelled) setUnitsLoading(false);
      });
    return () => {
      cancelled = true;
    };
  }, [caseId]);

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
      setError(transferErrorMessage(err));
    } finally {
      setSubmitting(false);
    }
  }

  if (!unitsLoading && unitsLoadError) {
    return (
      <section className="rounded-lg border border-border bg-card p-4 space-y-3">
        <SectionLabel>{COPY.transferSectionTitle}</SectionLabel>
        <p className="text-xs text-muted-foreground">{COPY.transferSectionHelp}</p>
        <p className="text-sm text-red-600 flex items-center gap-1">
          <AlertCircle className="h-4 w-4 shrink-0" />
          {unitsLoadError}
        </p>
      </section>
    );
  }

  if (!unitsLoading && units.length === 0) {
    return (
      <section className="rounded-lg border border-border bg-card p-4 space-y-3">
        <SectionLabel>{COPY.transferSectionTitle}</SectionLabel>
        <p className="text-xs text-muted-foreground">{COPY.transferSectionHelp}</p>
        <p className="text-sm text-muted-foreground">{COPY.transferNoUnitsAvailable}</p>
      </section>
    );
  }

  return (
    <section className="rounded-lg border border-border bg-card p-4 space-y-3">
      <SectionLabel>{COPY.transferSectionTitle}</SectionLabel>
      <p className="text-xs text-muted-foreground">{COPY.transferSectionHelp}</p>
      {unitsLoading ? (
        <p className="text-sm text-muted-foreground">{COPY.transferLoadingUnits}</p>
      ) : (
        <label className="block text-sm space-y-1">
          <span className="text-muted-foreground">{COPY.transferUnitLabel}</span>
          <select
            value={selectedUnitId}
            onChange={(e) => setSelectedUnitId(e.target.value)}
            disabled={submitting || units.length === 0}
            className="w-full rounded border border-input bg-canvas px-3 py-2 text-sm"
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
        className="inline-flex items-center gap-2 rounded bg-primary px-3 py-2 text-sm text-primary-foreground hover:bg-primary/90 disabled:opacity-50"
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
    <section className="rounded-lg border border-border bg-card p-4 space-y-3">
      <SectionLabel>{COPY.uploadSectionTitle}</SectionLabel>
      <label className="flex items-center gap-2 text-sm text-foreground/80 cursor-pointer">
        <input
          type="checkbox"
          checked={visibleToCitizen}
          onChange={(e) => onVisibleToCitizenChange(e.target.checked)}
          disabled={uploading}
          className="rounded border-input"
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
          className="inline-flex items-center gap-2 rounded bg-primary px-3 py-2 text-sm text-primary-foreground hover:bg-primary/90 disabled:opacity-50"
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
      <div className="mx-auto max-w-[900px] px-6 py-8 animate-pulse space-y-4">
        <div className="h-6 w-48 rounded bg-border" />
        <div className="h-32 rounded bg-border" />
      </div>
    );
  }

  if (error || !detail) {
    return (
      <div className="mx-auto max-w-[900px] px-6 py-8">
        <button
          type="button"
          onClick={() => navigate('/internal/cases')}
          className="mb-4 flex items-center gap-1 text-sm text-primary hover:underline"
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
  const transferHint = transferBlockedHint(detail, currentUserId);

  return (
    <div className="mx-auto max-w-[900px] px-6 py-6 pb-20">
      <button
        type="button"
        onClick={() => navigate('/internal/cases')}
        className="mb-4 flex items-center gap-1.5 text-[12.5px] font-medium text-muted-foreground hover:text-foreground"
      >
        <ArrowLeft className="h-3.5 w-3.5" />
        {COPY.queueTitle}
      </button>

      <div className="mb-5 flex flex-wrap items-center gap-2.5">
        <h1 className="font-mono-case text-lg font-medium text-primary">{detail.caseCode}</h1>
        <StatusBadge status={detail.status} />
        <TintedStatusBadge badge={urgencyTinted(detail.urgencyLevel)} />
      </div>

      <div className="grid grid-cols-1 items-start gap-3.5 lg:grid-cols-[1fr_268px]">
        {/* Left column */}
        <div className="flex flex-col gap-3">
          <section className="rounded-lg border border-border bg-card p-5">
            <div className="mb-4 grid grid-cols-2 gap-3.5 text-sm">
              <div>
                <SectionLabel>{COPY.category}</SectionLabel>
                <p className="text-sm font-semibold">{detail.categoryName}</p>
              </div>
              <div>
                <SectionLabel>{COPY.urgency}</SectionLabel>
                <p className="text-sm font-semibold" style={{ color: urgencyTinted(detail.urgencyLevel).color }}>
                  {urgencyLabel(detail.urgencyLevel)}
                </p>
              </div>
              <div>
                <SectionLabel>{COPY.reportedAt}</SectionLabel>
                <p className="text-[13px] font-medium">{formatInternalDate(detail.reportedAt)}</p>
              </div>
              {detail.occurredAt && (
                <div>
                  <SectionLabel>{COPY.occurredAt}</SectionLabel>
                  <p className="text-[13px] font-medium">{formatInternalDate(detail.occurredAt)}</p>
                </div>
              )}
            </div>

            {(detail.hasWeapon || detail.isHappeningNow || detail.hasInjuredPeople) && (
              <div className="mb-4 flex flex-wrap gap-1.5">
                {detail.isHappeningNow && (
                  <span className="inline-flex h-6 items-center rounded border border-destructive/15 bg-red-50 px-2 text-[11.5px] font-semibold text-destructive">
                    {COPY.happeningNow}
                  </span>
                )}
                {detail.hasWeapon && (
                  <span className="inline-flex h-6 items-center rounded border border-warning/15 bg-orange-50 px-2 text-[11.5px] font-semibold text-warning">
                    {COPY.hasWeapon}
                  </span>
                )}
                {detail.hasInjuredPeople && (
                  <span className="inline-flex h-6 items-center rounded border border-warning/15 bg-orange-50 px-2 text-[11.5px] font-semibold text-warning">
                    {COPY.hasInjuredPeople}
                  </span>
                )}
              </div>
            )}

            <SectionLabel>{COPY.description}</SectionLabel>
            <p className="text-[13.5px] leading-relaxed text-foreground/80 whitespace-pre-wrap">
              {detail.description}
            </p>
          </section>

          <section className="rounded-lg border border-border bg-card p-4">
            <SectionLabel>Địa điểm</SectionLabel>
            <div className="flex items-start gap-2.5">
              <div className="mt-0.5 flex h-7 w-7 shrink-0 items-center justify-center rounded-md bg-canvas">
                <MapPin className="h-3 w-3 text-ink-secondary" />
              </div>
              <div>
                <p className="text-[13.5px] font-medium">{locationLabel ?? COPY.locationLoading}</p>
                {detail.location.addressText && (
                  <p className="mt-0.5 text-[12.5px] text-muted-foreground">
                    {detail.location.addressText}
                  </p>
                )}
              </div>
            </div>
          </section>

          {caseId && detail && canUploadEvidence(detail, currentUserId) && (
            <InternalEvidenceUploadPanel
              caseId={caseId}
              visibleToCitizen={shareWithReporter}
              onVisibleToCitizenChange={setShareWithReporter}
              onUploaded={() => void loadDetail(caseId)}
            />
          )}
        </div>

        {/* Right column */}
        <div className="flex flex-col gap-3">
          <section className="rounded-lg border border-border bg-card p-4">
            <SectionLabel>{COPY.assignmentTitle}</SectionLabel>
            {assignment.isUnassigned ? (
              <p className="text-sm text-warning">{COPY.assignmentEmpty}</p>
            ) : (
              <>
                <div className="mb-2.5 flex items-center gap-2">
                  <UserAvatar
                    name={detail.assignedOfficerUsername ?? assignment.officerLabel ?? '?'}
                    size="md"
                  />
                  <div>
                    <p className="text-[13px] font-semibold">{assignment.officerLabel}</p>
                    {detail.assignedOfficerUsername && (
                      <p className="text-[11px] text-muted-foreground">
                        {detail.assignedOfficerUsername}
                      </p>
                    )}
                  </div>
                </div>
                {assignment.unitLabel && (
                  <div className="rounded-md bg-canvas px-2.5 py-1.5 text-xs text-ink-secondary">
                    {assignment.unitLabel}
                  </div>
                )}
              </>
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

          {caseId && !canTransferToInvestigation(detail, currentUserId) && transferHint && (
            <section className="rounded-lg border border-amber-200 bg-amber-50 p-4 space-y-2">
              <SectionLabel>{COPY.transferSectionTitle}</SectionLabel>
              <p className="text-sm text-amber-800">{transferHint}</p>
            </section>
          )}

          {detail.evidence.length > 0 && (
            <section className="rounded-lg border border-border bg-card p-4">
              <SectionLabel>
                {COPY.evidenceTitle} ({detail.evidenceSummary.uploaded}/{detail.evidenceSummary.totalFiles})
              </SectionLabel>
              <ul className="space-y-2">
                {detail.evidence.map((e) => (
                  <InternalEvidenceViewRow key={e.id} item={e} />
                ))}
              </ul>
            </section>
          )}

          {detail.activityLog.length > 0 && (
            <section className="rounded-lg border border-border bg-card p-4">
              <SectionLabel>{COPY.activityLogTitle}</SectionLabel>
              <ul className="space-y-0">
                {detail.activityLog.map((entry, i) => (
                  <li
                    key={`${entry.createdAt}-${entry.eventType}-${entry.id ?? i}`}
                    className="flex gap-2.5 pb-3.5 last:pb-0"
                  >
                    <div className="flex flex-col items-center">
                      <span className="mt-0.5 text-xs leading-none text-primary" aria-hidden>
                        {caseEventIcon(entry.icon)}
                      </span>
                      {i < detail.activityLog.length - 1 && (
                        <span className="mt-1 w-px flex-1 bg-border" />
                      )}
                    </div>
                    <div className="min-w-0 flex-1">
                      <p className="text-xs font-semibold text-foreground">{entry.title}</p>
                      <p className="text-xs text-foreground/80">{entry.description}</p>
                      {entry.details.length > 0 && (
                        <ul className="mt-1 space-y-0.5">
                          {entry.details.map((item) => (
                            <li key={item.label} className="text-[10.5px] text-muted-foreground">
                              {item.label}: {formatDetailValue(item.value)}
                            </li>
                          ))}
                        </ul>
                      )}
                      <p className="mt-0.5 text-[10.5px] text-muted-foreground">
                        {entry.actorName} · {entry.actorRole}
                      </p>
                      <p className="text-[10.5px] text-muted-foreground">
                        {formatInternalDate(entry.createdAt)}
                      </p>
                    </div>
                  </li>
                ))}
              </ul>
            </section>
          )}

          <div className="rounded-md border border-accent/20 bg-amber-50 px-3 py-2.5 text-[11.5px] leading-snug text-amber-900/80">
            {COPY.internalModeNote}
          </div>
        </div>
      </div>
    </div>
  );
}
