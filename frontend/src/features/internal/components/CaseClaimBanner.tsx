import { useState } from 'react';
import { Loader2, HandMetal } from 'lucide-react';
import { toast } from 'sonner';
import {
  claimInternalCase,
  type DutyShiftMe,
  type InternalCaseDetail,
} from '@/features/internal/api/internalCaseApi';
import { onDutyForCaseDetail } from '@/features/internal/dutyShiftUtils';
import { canClaimCase } from '@/features/internal/internalCaseAccess';
import { Button } from '@/components/ui/button';
import { ApiError } from '@/shared/api/types';
import { apiErrorMessage } from '@/shared/api/apiError';

const COPY = {
  readOnlyBanner:
    'Vụ việc đang trong hàng đợi đơn vị. Nhận vụ việc để bắt đầu xử lý.',
  claimTitle: 'Nhận vụ việc',
  claimHelp:
    'Xác nhận tiếp nhận vụ việc — trạng thái sẽ chuyển sang Đang xác minh.',
  claimButton: 'TIẾN HÀNH XÁC MINH',
  claimSuccess: 'Đã nhận vụ việc — đang xác minh',
  investigationClaimTitle: 'Nhận điều tra',
  investigationClaimHelp:
    'Xác nhận tiếp nhận vụ việc — bạn sẽ là điều tra viên phụ trách.',
  investigationClaimButton: 'Nhận điều tra',
  investigationClaimSuccess: 'Đã nhận vụ việc — đang điều tra',
  claimError: 'Không thể nhận vụ việc. Kiểm tra ca trực và thử lại.',
  alreadyClaimed: 'Vụ việc đã được cán bộ khác nhận.',
  offDutyError: 'Bạn cần trong ca trực để nhận vụ việc.',
  offDutyHint: 'Bạn chưa trong ca trực — không thể nhận vụ việc.',
  offDutyTooltip: 'Bạn chưa trong ca trực',
  wrongUnitHint: 'Ca trực hiện tại không thuộc đơn vị xử lý vụ việc này.',
} as const;

function apiMessage(err: unknown): string {
  if (err instanceof ApiError) {
    if (err.status === 409) return COPY.alreadyClaimed;
    if (err.status === 403) return COPY.offDutyError;
    return apiErrorMessage(err, COPY.claimError);
  }
  return COPY.claimError;
}

export function CaseClaimBanner({
  caseId,
  detail,
  duty,
  dutyLoading,
  onClaimed,
  mutationsDisabled = false,
}: {
  caseId: string;
  detail: InternalCaseDetail;
  duty: DutyShiftMe | null;
  dutyLoading: boolean;
  onClaimed: (updated: InternalCaseDetail) => void;
  mutationsDisabled?: boolean;
}) {
  const [claiming, setClaiming] = useState(false);
  const mayClaim = canClaimCase(detail) && !mutationsDisabled;
  const dutyReady = onDutyForCaseDetail(duty, detail);
  const isInvestigationClaim = detail.status === 'TRANSFERRED_TO_INVESTIGATION';
  const claimCopy = isInvestigationClaim
    ? {
        title: COPY.investigationClaimTitle,
        help: COPY.investigationClaimHelp,
        button: COPY.investigationClaimButton,
        success: COPY.investigationClaimSuccess,
      }
    : {
        title: COPY.claimTitle,
        help: COPY.claimHelp,
        button: COPY.claimButton,
        success: COPY.claimSuccess,
      };

  if (detail.primaryOfficerId) {
    return null;
  }

  async function handleClaim() {
    setClaiming(true);
    try {
      const updated = await claimInternalCase(caseId);
      toast.success(claimCopy.success);
      onClaimed(updated);
    } catch (err) {
      toast.error(apiMessage(err));
    } finally {
      setClaiming(false);
    }
  }

  if (mayClaim) {
    const claimDisabled = claiming || dutyLoading || !dutyReady;
    const offDutyHint =
      !dutyLoading && duty && !duty.onDuty
        ? COPY.offDutyHint
        : !dutyLoading && duty?.onDuty && !dutyReady
          ? COPY.wrongUnitHint
          : null;

    return (
      <section className="rounded-lg border border-primary/20 bg-[#EEF4FF] p-4">
        <div className="flex items-start gap-3">
          <div className="mt-0.5 flex h-8 w-8 shrink-0 items-center justify-center rounded-full bg-primary/10">
            <HandMetal className="h-4 w-4 text-primary" />
          </div>
          <div className="flex-1 space-y-2">
            <p className="text-sm font-semibold text-primary">{claimCopy.title}</p>
            <p className="text-[12.5px] text-foreground/80">{claimCopy.help}</p>
            {offDutyHint && (
              <p className="text-[12.5px] text-amber-800">{offDutyHint}</p>
            )}
            <Button
              type="button"
              size="sm"
              disabled={claimDisabled}
              title={!dutyReady && !dutyLoading ? COPY.offDutyTooltip : undefined}
              onClick={() => void handleClaim()}
            >
              {claiming || dutyLoading ? (
                <Loader2 className="mr-2 h-4 w-4 animate-spin" />
              ) : null}
              {claimCopy.button}
            </Button>
          </div>
        </div>
      </section>
    );
  }

  return (
    <section className="rounded-lg border border-amber-200 bg-amber-50 px-4 py-3">
      <p className="text-[13px] text-amber-900">{COPY.readOnlyBanner}</p>
    </section>
  );
}
