import { useState } from 'react';
import { Loader2 } from 'lucide-react';
import {
  closeCase,
  SPAM_CLOSURE_DESCRIPTION,
  type InternalCaseDetail,
} from '@/features/internal/api/internalCaseApi';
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
  title: 'Đánh dấu tin giả',
  description: 'Người báo cáo sẽ thấy thông báo cố định sau. Hành động này không thể sửa kết quả đã công bố.',
  previewLabel: 'Nội dung hiển thị với người báo cáo',
  confirm: 'Xác nhận đánh dấu tin giả',
  cancel: 'Hủy',
  error: 'Không thể đóng hồ sơ. Thử lại.',
} as const;

export function SpamCloseDialog({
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
      await closeCase(caseId, {
        toStatus: 'SPAM',
        version: detail.version,
        lockToken,
      });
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

        <div className="space-y-2">
          <p className="text-sm font-medium text-foreground">{COPY.previewLabel}</p>
          <p className="rounded-md border border-border bg-canvas px-3 py-2 text-sm text-foreground/80">
            {SPAM_CLOSURE_DESCRIPTION}
          </p>
          {error && <p className="text-sm text-red-600">{error}</p>}
        </div>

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
            className="inline-flex items-center gap-2 rounded bg-destructive px-3 py-2 text-sm text-destructive-foreground disabled:opacity-50"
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
