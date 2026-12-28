import DOMPurify from 'dompurify';
import { Loader2 } from 'lucide-react';
import { useEffect, useState } from 'react';

import {
  getCaseNoteVersions,
  type CaseNoteVersion,
} from '@/features/internal/api/internalNotesApi';
import { formatDateTime } from '@/shared/formatDateTime';
import { AppDialog } from '@/shared/components/app';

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
    <AppDialog
      open={open}
      onClose={() => onOpenChange(false)}
      title={COPY.title}
      maxWidth="md"
    >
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
        <ol className="max-h-[70vh] space-y-3 overflow-y-auto">
          {versions.map((v) => (
            <li
              key={v.version}
              className={`space-y-2 rounded-lg border p-3 ${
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
                <time dateTime={v.editedAt}>{formatDateTime(v.editedAt)}</time>
              </div>
              <div
                className="prose prose-sm max-w-none text-[13px] text-foreground/90"
                dangerouslySetInnerHTML={{ __html: sanitizeHtml(v.bodyHtml) }}
              />
            </li>
          ))}
        </ol>
      )}
    </AppDialog>
  );
}
