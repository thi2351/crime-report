import type { InternalCaseDetail } from '@/features/internal/api/internalCaseApi';
import type { DutyShiftMe } from '@/features/internal/api/internalCaseApi';
import { urgencyTinted, internalStatusTinted } from '@/features/internal/internalCaseUi';
import { TintedStatusBadge } from '@/shared/components/TintedStatusBadge';
import { DutyShiftChip } from '@/features/internal/components/DutyShiftChip';

export function CaseDetailHeader({
  detail,
  duty,
  dutyLoading,
}: {
  detail: InternalCaseDetail;
  duty: DutyShiftMe | null;
  dutyLoading?: boolean;
}) {
  return (
    <div className="mb-5 flex flex-wrap items-center gap-2.5">
      <h1 className="font-mono-case text-lg font-medium text-primary">{detail.caseCode}</h1>
      <TintedStatusBadge badge={internalStatusTinted(detail.status)} />
      <TintedStatusBadge badge={urgencyTinted(detail.urgencyLevel)} />
      <DutyShiftChip duty={duty} loading={dutyLoading} />
    </div>
  );
}
