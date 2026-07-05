import { useRef, useState } from 'react';
import { Loader2 } from 'lucide-react';
import { putEvidenceContent } from '@/features/evidence/api/evidenceApi';
import {
  closeCase,
  confirmClosureAttachmentUpload,
  initiateClosureAttachment,
  MAX_CLOSURE_ATTACHMENT_BYTES,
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
  title: 'Đóng hồ sơ — Hoàn tất xử lý',
  description: 'Mô tả kết quả cho người báo cáo (bắt buộc nếu không có tệp đính kèm).',
  resultLabel: 'Kết quả xử lý',
  fileLabel: 'Tệp đính kèm (tùy chọn, tối đa 100 MB)',
  pickFile: 'Chọn tệp',
  confirm: 'Xác nhận đóng hồ sơ',
  cancel: 'Hủy',
  fileTooLarge: 'Tệp vượt quá 100 MB.',
  required: 'Cần mô tả hoặc tệp đính kèm.',
  error: 'Không thể đóng hồ sơ. Thử lại.',
} as const;

export function CloseCaseDialog({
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
  const fileInputRef = useRef<HTMLInputElement>(null);
  const [description, setDescription] = useState('');
  const [file, setFile] = useState<File | null>(null);
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [conflictKind, setConflictKind] = useState<MutationConflictKind | null>(null);

  function reset() {
    setDescription('');
    setFile(null);
    setError(null);
    if (fileInputRef.current) fileInputRef.current.value = '';
  }

  async function handleSubmit() {
    const trimmed = description.trim();
    if (!trimmed && !file) {
      setError(COPY.required);
      return;
    }
    if (file && file.size > MAX_CLOSURE_ATTACHMENT_BYTES) {
      setError(COPY.fileTooLarge);
      return;
    }

    setSubmitting(true);
    setError(null);
    try {
      let attachmentId: string | undefined;
      if (file) {
        const initiated = await initiateClosureAttachment(caseId, {
          fileName: file.name,
          mimeType: file.type || 'application/octet-stream',
          fileSize: file.size,
        });
        attachmentId = initiated.attachmentId;
        await putEvidenceContent(initiated.uploadUrl, file);
        await confirmClosureAttachmentUpload(attachmentId);
      }

      await closeCase(caseId, {
        toStatus: 'RESOLVED',
        version: detail.version,
        description: trimmed || undefined,
        attachmentId,
        lockToken,
      });
      reset();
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
        if (!next) reset();
        onOpenChange(next);
      }}
    >
      <DialogContent className="sm:max-w-md">
        <DialogHeader>
          <DialogTitle>{COPY.title}</DialogTitle>
          <DialogDescription>{COPY.description}</DialogDescription>
        </DialogHeader>

        <div className="space-y-3">
          <label className="block text-sm">
            <span className="font-medium text-foreground">{COPY.resultLabel}</span>
            <textarea
              value={description}
              onChange={(e) => setDescription(e.target.value)}
              rows={4}
              disabled={submitting}
              className="mt-1 w-full rounded-md border border-input bg-background px-3 py-2 text-sm"
            />
          </label>

          <div>
            <span className="text-sm font-medium text-foreground">{COPY.fileLabel}</span>
            <div className="mt-1 flex items-center gap-2">
              <input
                ref={fileInputRef}
                type="file"
                className="hidden"
                onChange={(e) => setFile(e.target.files?.[0] ?? null)}
              />
              <button
                type="button"
                disabled={submitting}
                onClick={() => fileInputRef.current?.click()}
                className="rounded border border-border px-3 py-1.5 text-sm hover:bg-canvas disabled:opacity-50"
              >
                {COPY.pickFile}
              </button>
              {file && <span className="text-xs text-muted-foreground truncate">{file.name}</span>}
            </div>
          </div>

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
