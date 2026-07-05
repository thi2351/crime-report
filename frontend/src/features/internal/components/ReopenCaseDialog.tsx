import { useState } from 'react';
import { Loader2 } from 'lucide-react';
import { reopenCase, type InternalCaseDetail } from '@/features/internal/api/internalCaseApi';
import { ApiError } from '@/shared/api/types';
import { classifyMutationError, type MutationConflictKind } from '@/features/internal/caseMutationErrors';
import { VersionConflictDialog } from '@/features/internal/components/VersionConflictDialog';
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
} from '@/components/ui/dialog';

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
      <Dialog
        open={open}
        onOpenChange={(next) => {
          if (!next) setError(null);
          onOpenChange(next);
        }}
      >
        <DialogContent className="sm:max-w-md">
          <DialogHeader>
            <DialogTitle>{COPY.title}</DialogTitle>
            <DialogDescription>{COPY.description}</DialogDescription>
          </DialogHeader>

          {error && <p className="text-sm text-red-600">{error}</p>}

          <DialogFooter>
            <button
              type="button"
              disabled={submitting}
              onClick={() => onOpenChange(false)}
              className="rounded border border-border px-3 py-2 text-sm"
            >
              {COPY.cancel}
            </button>
            <button
              type="button"
              disabled={submitting}
              onClick={() => void handleSubmit()}
              className="inline-flex items-center gap-2 rounded bg-primary px-3 py-2 text-sm text-primary-foreground disabled:opacity-50"
            >
              {submitting && <Loader2 className="h-4 w-4 animate-spin" />}
              {COPY.confirm}
            </button>
          </DialogFooter>
        </DialogContent>
      </Dialog>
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
