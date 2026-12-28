import { useState } from 'react';
import { reopenCase, type InternalCaseDetail } from '@/features/internal/api/internalCaseApi';
import { ApiError } from '@/shared/api/types';
import { classifyMutationError, type MutationConflictKind } from '@/features/internal/caseMutationErrors';
import { VersionConflictDialog } from '@/features/internal/components/VersionConflictDialog';
import { AppButton, AppDialog } from '@/shared/components/app';

const COPY = {
  title: 'Mở lại hồ sơ',
  description:
    'Kết quả đóng hiện tại sẽ được lưu lịch sử. Hồ sơ trở về trạng thái trước khi đóng để tiếp tục xử lý.',
  confirm: 'Xác nhận mở lại',
  cancel: 'Hủy',
  error: 'Không thể mở lại hồ sơ. Thử lại.',
} as const;

export function ReopenCaseDialog({
  open,
  onOpenChange,
  caseId,
  detail,
  onSuccess,
  lockToken = null,
}: {
  open: boolean;
  onOpenChange: (open: boolean) => void;
  caseId: string;
  detail: InternalCaseDetail;
  onSuccess: () => void;
  lockToken?: string | null;
}) {
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [conflictKind, setConflictKind] = useState<MutationConflictKind | null>(null);

  async function handleSubmit() {
    setSubmitting(true);
    setError(null);
    try {
      await reopenCase(caseId, { version: detail.version, lockToken });
      onOpenChange(false);
      onSuccess();
    } catch (err) {
      const kind = classifyMutationError(err);
      if (kind) {
        setConflictKind(kind);
        return;
      }
      setError(err instanceof ApiError ? err.message : COPY.error);
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <>
      <AppDialog
        open={open}
        onClose={() => {
          setError(null);
          onOpenChange(false);
        }}
        title={COPY.title}
        description={COPY.description}
        actions={
          <>
            <AppButton variant="text" disabled={submitting} onClick={() => onOpenChange(false)}>
              {COPY.cancel}
            </AppButton>
            <AppButton variant="contained" loading={submitting} onClick={() => void handleSubmit()}>
              {COPY.confirm}
            </AppButton>
          </>
        }
      >
        {error ? <p className="text-sm text-red-600">{error}</p> : null}
      </AppDialog>
      {conflictKind && (
        <VersionConflictDialog
          open={conflictKind !== null}
          kind={conflictKind}
          onOpenChange={(next) => {
            if (!next) setConflictKind(null);
          }}
          onRefresh={onSuccess}
        />
      )}
    </>
  );
}
