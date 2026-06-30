import DOMPurify from 'dompurify';
import { History, Loader2 } from 'lucide-react';
import { useEffect, useState } from 'react';

import {
  getCaseNoteVersions,
  type CaseNoteVersion,
} from '@/features/internal/api/internalNotesApi';
import { formatInternalDate } from '@/features/internal/internalCaseUi';
import {
  Dialog,
  DialogContent,
  DialogHeader,
  DialogTitle,
} from '@/components/ui/dialog';

const COPY = {
  title: 'Lịch sử phiên bản',
  versionLabel: 'Phiên bản',
  loadError: 'Không thể tải lịch sử phiên bản.',
  empty: 'Chưa có phiên bản.',
} as const;

function sanitizeHtml(html: string): string {
  return DOMPurify.sanitize(html, {
    ADD_ATTR: ['target', 'rel'],
  });
}

type NoteVersionHistoryDialogProps = {
  open: boolean;
  onOpenChange: (open: boolean) => void;
  caseId: string;
  noteId: string | null;
  highlightVersion?: number | null;
};

export function NoteVersionHistoryDialog({
  open,
  onOpenChange,
  caseId,
  noteId,
  highlightVersion,
}: NoteVersionHistoryDialogProps) {
  const [versions, setVersions] = useState<CaseNoteVersion[]>([]);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    if (!open || !noteId) {
      setVersions([]);
      setError(null);
      return;
    }
    setLoading(true);
    setError(null);
    void getCaseNoteVersions(caseId, noteId)
      .then(setVersions)
      .catch(() => setError(COPY.loadError))
      .finally(() => setLoading(false));
  }, [open, caseId, noteId]);

  return (
    <Dialog open={open} onOpenChange={onOpenChange}>
      <DialogContent className="max-w-lg max-h-[85vh] overflow-y-auto">
        <DialogHeader>
          <DialogTitle className="flex items-center gap-2 text-base">
            <History className="h-4 w-4" />
            {COPY.title}
          </DialogTitle>
        </DialogHeader>

        {loading && (
          <div className="flex justify-center py-8">
            <Loader2 className="h-6 w-6 animate-spin text-muted-foreground" />
          </div>
        )}

        {error && <p className="text-sm text-red-600">{error}</p>}

        {!loading && !error && versions.length === 0 && (
          <p className="text-sm text-muted-foreground">{COPY.empty}</p>
        )}

        {!loading && versions.length > 0 && (
          <ol className="space-y-3">
            {versions.map((v) => (
              <li
                key={v.version}
                className={`rounded-lg border p-3 space-y-2 ${
                  highlightVersion === v.version
                    ? 'border-primary/40 bg-primary/[0.04]'
                    : 'border-border bg-card'
                }`}
              >
                <div className="flex items-center justify-between gap-2 text-xs text-muted-foreground">
                  <span className="font-medium text-foreground">
                    {COPY.versionLabel} {v.version}
                  </span>
                  <span>{v.editedByUsername}</span>
                  <time dateTime={v.editedAt}>{formatInternalDate(v.editedAt)}</time>
                </div>
                <div
                  className="prose prose-sm max-w-none text-[13px] text-foreground/90"
                  dangerouslySetInnerHTML={{ __html: sanitizeHtml(v.bodyHtml) }}
                />
              </li>
            ))}
          </ol>
        )}
      </DialogContent>
    </Dialog>
  );
}
