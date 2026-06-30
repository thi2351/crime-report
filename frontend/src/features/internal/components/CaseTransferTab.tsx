import { useEffect, useState } from 'react';
import { AlertCircle, Loader2 } from 'lucide-react';
import { toast } from 'sonner';
import {
  getRoutingTargetUnits,
  initiateCaseRouting,
  initiateInvestigationHandoff,
  listInvestigationTargetUnits,
  type InternalCaseDetail,
  type InvestigationTargetUnit,
  type PoliceUnitSummary,
  type RoutingTargetOption,
} from '@/features/internal/api/internalCaseApi';
import {
  canAdjustRouting,
  canTransferToInvestigation,
  isPrimaryOnCase,
} from '@/features/internal/internalCaseAccess';
import { SectionLabel } from '@/shared/components/SectionLabel';
import { apiErrorMessage } from '@/shared/api/apiError';

const COPY = {
  readOnlyNoPermission:
    'Bạn không có quyền chuyển giao vụ việc này. Liên hệ cán bộ được gán hoặc chỉ huy đơn vị.',
  submitSuccessToast: 'Đã gửi yêu cầu chuyển. Chờ đơn vị nhận xác nhận.',
  submit: 'Gửi yêu cầu',
  reasonLabel: 'Lý do',
  reasonRequired: 'Vui lòng nhập lý do chuyển giao.',
  loadingUnits: 'Đang tải danh sách đơn vị...',
  ward: {
    sectionTitle: 'Điều chỉnh đơn vị phụ trách',
    sectionHelp: 'Sai địa bàn hoặc cần cấp tỉnh tiếp nhận — đơn vị đích phải xác nhận.',
    unitLabel: 'Chuyển sang đơn vị',
    error: 'Không thể gửi yêu cầu. Thử lại.',
    escalateSuffix: 'Chuyển cấp tỉnh',
  },
  investigation: {
    sectionTitle: 'Chuyển sang điều tra',
    sectionHelp: 'Kết thúc xác minh, chuyển sang điều tra viên. Đơn vị đích phải xác nhận.',
    unitLabel: 'Đơn vị điều tra',
    error: 'Không thể gửi yêu cầu. Thử lại.',
    noUnits: 'Không có phòng điều tra khả dụng cho vụ việc này.',
    recommendedTitle: 'Đề xuất',
    scopeWard: 'Tổng hợp phường',
    scopeProvince: 'Chuyên môn tỉnh',
    selectUnit: 'Chọn đơn vị điều tra',
  },
  transferAlreadyDone: 'Vụ việc đã chuyển sang điều tra — không thể chuyển lại ở bước xác minh.',
  transferWrongOfficer: 'Vụ việc đang gán cho {officer}.',
} as const;

type TransferPanelMode = 'wardRouting' | 'investigationHandoff';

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

function investigationTargetLabel(unit: InvestigationTargetUnit): string {
  const scope =
    unit.scope === 'PROVINCE_SPECIALIZED'
      ? COPY.investigation.scopeProvince
      : COPY.investigation.scopeWard;
  return `${unit.name} (${scope})`;
}

function recommendedUnitLabel(unit: PoliceUnitSummary, units: InvestigationTargetUnit[]): string {
  const match = units.find((u) => u.id === unit.id);
  if (match) return investigationTargetLabel(match);
  return unit.name;
}

function TransferWizardPanel({
  mode,
  caseId,
  detail,
  onSuccess,
}: {
  mode: TransferPanelMode;
  caseId: string;
  detail: InternalCaseDetail;
  onSuccess: () => void;
}) {
  const isWard = mode === 'wardRouting';
  const sectionCopy = isWard ? COPY.ward : COPY.investigation;

  const [routingTargets, setRoutingTargets] = useState<RoutingTargetOption[]>([]);
  const [investigationUnits, setInvestigationUnits] = useState<InvestigationTargetUnit[]>([]);
  const [recommended, setRecommended] = useState<PoliceUnitSummary[]>([]);
  const [unitsLoading, setUnitsLoading] = useState(true);
  const [unitsLoadError, setUnitsLoadError] = useState<string | null>(null);
  const [selectedUnitId, setSelectedUnitId] = useState('');
  const [reason, setReason] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    let cancelled = false;
    setUnitsLoading(true);
    setUnitsLoadError(null);

    const load = isWard
      ? getRoutingTargetUnits(caseId).then((response) => {
          if (cancelled) return;
          setRoutingTargets(response.targets);
          if (response.targets.length > 0) {
            setSelectedUnitId(response.targets[0].unit.id);
          }
        })
      : Promise.all([listInvestigationTargetUnits(caseId), getRoutingTargetUnits(caseId)]).then(
          ([list, routingTargetsResponse]) => {
            if (cancelled) return;
            setInvestigationUnits(list);
            setRecommended(routingTargetsResponse.recommendedInvestigationUnits ?? []);
            if (list.length > 0) {
              const preferred =
                routingTargetsResponse.recommendedInvestigationUnits?.find((u) =>
                  list.some((t) => t.id === u.id),
                ) ?? list[0];
              setSelectedUnitId(preferred.id);
            }
          },
        );

    load
      .catch((err) => {
        if (!cancelled) {
          setUnitsLoadError(apiErrorMessage(err, sectionCopy.error));
        }
      })
      .finally(() => {
        if (!cancelled) setUnitsLoading(false);
      });

    return () => {
      cancelled = true;
    };
  }, [caseId, isWard, sectionCopy.error]);

  const reasonReady = reason.trim().length > 0;

  async function submit() {
    if (submitting || !selectedUnitId || !reasonReady) return;
    setError(null);
    setSubmitting(true);
    try {
      if (isWard) {
        await initiateCaseRouting(caseId, {
          targetUnitId: selectedUnitId,
          reason: reason.trim(),
          version: detail.version,
        });
      } else {
        await initiateInvestigationHandoff(caseId, {
          targetUnitId: selectedUnitId,
          reason: reason.trim(),
          version: detail.version,
        });
      }
      toast.success(COPY.submitSuccessToast);
      onSuccess();
    } catch (err) {
      setError(apiErrorMessage(err, sectionCopy.error));
    } finally {
      setSubmitting(false);
    }
  }

  if (!unitsLoading && unitsLoadError) {
    return (
      <section className="rounded-lg border border-border bg-card p-4 space-y-3">
        <SectionLabel>{sectionCopy.sectionTitle}</SectionLabel>
        <p className="text-xs text-muted-foreground">{sectionCopy.sectionHelp}</p>
        <p className="text-sm text-red-600 flex items-center gap-1">
          <AlertCircle className="h-4 w-4 shrink-0" />
          {unitsLoadError}
        </p>
      </section>
    );
  }

  if (!isWard && !unitsLoading && investigationUnits.length === 0) {
    return (
      <section className="rounded-lg border border-border bg-card p-4 space-y-3">
        <SectionLabel>{sectionCopy.sectionTitle}</SectionLabel>
        <p className="text-xs text-muted-foreground">{sectionCopy.sectionHelp}</p>
        <p className="text-sm text-muted-foreground">{COPY.investigation.noUnits}</p>
      </section>
    );
  }

  const unitOptionsEmpty = isWard ? routingTargets.length === 0 : investigationUnits.length === 0;

  return (
    <section className="rounded-lg border border-border bg-card p-4 space-y-3">
      <SectionLabel>{sectionCopy.sectionTitle}</SectionLabel>
      <p className="text-xs text-muted-foreground">{sectionCopy.sectionHelp}</p>
      {unitsLoading ? (
        <p className="text-sm text-muted-foreground">{COPY.loadingUnits}</p>
      ) : (
        <>
          {!isWard && recommended.length > 0 && (
            <div className="space-y-2">
              <p className="text-xs font-medium text-muted-foreground">
                {COPY.investigation.recommendedTitle}
              </p>
              <div className="flex flex-wrap gap-2">
                {recommended.map((unit) => {
                  const isSelected = selectedUnitId === unit.id;
                  const isHighlighted = unit.code === 'UNIT-PA05';
                  return (
                    <button
                      key={unit.id}
                      type="button"
                      onClick={() => setSelectedUnitId(unit.id)}
                      disabled={submitting}
                      className={`rounded-md border px-3 py-2 text-left text-xs transition-colors disabled:opacity-50 ${
                        isSelected
                          ? 'border-primary bg-primary/5 text-primary'
                          : 'border-border bg-canvas hover:border-primary/40'
                      } ${isHighlighted ? 'ring-1 ring-primary/30' : ''}`}
                    >
                      <span className="block font-semibold">{unit.name}</span>
                      <span className="text-muted-foreground">
                        {recommendedUnitLabel(unit, investigationUnits)}
                      </span>
                    </button>
                  );
                })}
              </div>
            </div>
          )}
          <label className="block text-sm space-y-1">
            <span className="text-muted-foreground">{COPY.reasonLabel} *</span>
            <textarea
              value={reason}
              onChange={(e) => setReason(e.target.value)}
              rows={2}
              className="w-full rounded border border-input bg-canvas px-3 py-2 text-sm"
              disabled={submitting}
              placeholder={COPY.reasonRequired}
            />
          </label>
          <label className="block text-sm space-y-1">
            <span className="text-muted-foreground">{sectionCopy.unitLabel}</span>
            <select
              value={selectedUnitId}
              onChange={(e) => setSelectedUnitId(e.target.value)}
              disabled={submitting || unitOptionsEmpty}
              className="w-full rounded border border-input bg-canvas px-3 py-2 text-sm"
            >
              {unitOptionsEmpty && <option value="">—</option>}
              {isWard
                ? routingTargets.map((target) => (
                    <option key={target.unit.id} value={target.unit.id}>
                      {target.unit.name}
                      {target.routingType === 'ESCALATE'
                        ? ` (${COPY.ward.escalateSuffix})`
                        : ''}
                    </option>
                  ))
                : investigationUnits.map((unit) => (
                    <option key={unit.id} value={unit.id}>
                      {investigationTargetLabel(unit)}
                    </option>
                  ))}
            </select>
          </label>
        </>
      )}
      <button
        type="button"
        onClick={() => void submit()}
        disabled={submitting || unitsLoading || !selectedUnitId || !reasonReady}
        className="inline-flex items-center gap-2 rounded bg-primary px-3 py-2 text-sm text-primary-foreground hover:bg-primary/90 disabled:opacity-50"
      >
        {submitting ? <Loader2 className="h-4 w-4 animate-spin" /> : null}
        {COPY.submit}
      </button>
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
  onSuccess,
}: {
  caseId: string;
  detail: InternalCaseDetail;
  currentUserId: string | null;
  onSuccess: () => void;
}) {
  const transferHint = transferBlockedHint(detail, currentUserId);
  const showRouting = canAdjustRouting(detail, currentUserId);
  const showTransfer = canTransferToInvestigation(detail, currentUserId);

  if (!showRouting && !showTransfer && !transferHint) {
    return (
      <div className="rounded-lg border border-border bg-card p-8 text-center">
        <p className="text-sm text-muted-foreground">{COPY.readOnlyNoPermission}</p>
      </div>
    );
  }

  return (
    <div className="flex flex-col gap-3">
      {showRouting && (
        <TransferWizardPanel mode="wardRouting" caseId={caseId} detail={detail} onSuccess={onSuccess} />
      )}
      {showTransfer && (
        <TransferWizardPanel
          mode="investigationHandoff"
          caseId={caseId}
          detail={detail}
          onSuccess={onSuccess}
        />
      )}
      {!showTransfer && transferHint && (
        <section className="rounded-lg border border-amber-200 bg-amber-50 p-4 space-y-2">
          <SectionLabel>{COPY.investigation.sectionTitle}</SectionLabel>
          <p className="text-sm text-amber-800">{transferHint}</p>
        </section>
      )}
    </div>
  );
}
