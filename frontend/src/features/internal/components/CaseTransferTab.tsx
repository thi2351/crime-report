import { useEffect, useState } from 'react';
import { AlertCircle, Loader2 } from 'lucide-react';
import {
  changeInternalCaseStatus,
  getRoutingTargetUnits,
  initiateCaseRouting,
  listInvestigationTargetUnits,
  type InternalCaseDetail,
  type PoliceUnitSummary,
  type RoutingTargetOption,
} from '@/features/internal/api/internalCaseApi';
import {
  canAdjustRouting,
  canTransferToInvestigation,
  isPrimaryOnCase,
} from '@/features/internal/internalCaseAccess';
import { SectionLabel } from '@/shared/components/SectionLabel';
import { ApiError } from '@/shared/api/types';

const COPY = {
  placeholder:
    'Chuyển giao vụ việc (điều chỉnh đơn vị, chuyển điều tra) sẽ có wizard đầy đủ ở phiên bản sau.',
  transferSectionTitle: 'Chuyển sang điều tra',
  transferSectionHelp: 'Kết thúc xác minh, chuyển sang điều tra viên.',
  transferUnitLabel: 'Đơn vị điều tra',
  transferConfirm: 'Xác nhận chuyển',
  transferSuccess: 'Đã chuyển vụ việc sang điều tra',
  transferError: 'Không thể chuyển vụ việc. Thử lại.',
  transferNoUnitsAvailable:
    'Không có đơn vị điều tra chuyên trách cho danh mục này trong tỉnh.',
  transferAlreadyDone: 'Vụ việc đã chuyển sang điều tra — không thể chuyển lại ở bước xác minh.',
  transferWrongOfficer: 'Vụ việc đang gán cho {officer}.',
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
} as const;

function apiProblemMessage(err: ApiError): string | null {
  const fromErrors = err.problem.errors?.find((e) => e.message)?.message;
  if (fromErrors) return fromErrors;
  if (err.problem.detail) return err.problem.detail;
  return null;
}

function transferBlockedHint(detail: InternalCaseDetail, currentUserId: string | null): string | null {
  if (detail.status === 'TRANSFERRED_TO_INVESTIGATION') {
    return COPY.transferAlreadyDone;
  }
  if (detail.status !== 'VERIFYING') {
    return null;
  }
  if (!detail.primaryOfficerId || !currentUserId) {
    return null;
  }
  if (!isPrimaryOnCase(detail, currentUserId)) {
    const officer = detail.primaryOfficerUsername ?? 'cán bộ được gán';
    return COPY.transferWrongOfficer.replace('{officer}', officer);
  }
  return null;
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
      <button
        type="button"
        onClick={() => void submit()}
        disabled={submitting || unitsLoading || !targetUnitId}
        className="inline-flex items-center gap-2 rounded bg-primary px-3 py-2 text-sm text-primary-foreground hover:bg-primary/90 disabled:opacity-50"
      >
        {submitting ? <Loader2 className="h-4 w-4 animate-spin" /> : null}
        {COPY.routingSubmit}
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
        handlingUnitId: selectedUnitId,
        reason: 'Chuyển sang điều tra',
        version: detail.version,
      });
      setSuccess(COPY.transferSuccess);
      onTransferred();
    } catch (err) {
      setError(err instanceof ApiError ? (apiProblemMessage(err) ?? COPY.transferError) : COPY.transferError);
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

export function CaseTransferTab({
  caseId,
  detail,
  currentUserId,
  onRouted,
  onTransferred,
}: {
  caseId: string;
  detail: InternalCaseDetail;
  currentUserId: string | null;
  onRouted: () => void;
  onTransferred: () => void;
}) {
  const transferHint = transferBlockedHint(detail, currentUserId);
  const showRouting = canAdjustRouting(detail, currentUserId);
  const showTransfer = canTransferToInvestigation(detail, currentUserId);

  if (!showRouting && !showTransfer && !transferHint) {
    return (
      <div className="rounded-lg border border-border bg-card p-8 text-center">
        <p className="text-sm text-muted-foreground">{COPY.placeholder}</p>
      </div>
    );
  }

  return (
    <div className="flex flex-col gap-3">
      {showRouting && (
        <RoutingAdjustmentPanel caseId={caseId} detail={detail} onRouted={onRouted} />
      )}
      {showTransfer && (
        <TransferToInvestigationPanel
          caseId={caseId}
          detail={detail}
          onTransferred={onTransferred}
        />
      )}
      {!showTransfer && transferHint && (
        <section className="rounded-lg border border-amber-200 bg-amber-50 p-4 space-y-2">
          <SectionLabel>{COPY.transferSectionTitle}</SectionLabel>
          <p className="text-sm text-amber-800">{transferHint}</p>
        </section>
      )}
    </div>
  );
}
