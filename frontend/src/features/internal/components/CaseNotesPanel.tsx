import { useCallback, useEffect, useState } from 'react';
import ReactQuill from 'react-quill-new';
import { History, Loader2, Plus } from 'lucide-react';
import { toast } from 'sonner';
import DOMPurify from 'dompurify';
import 'react-quill-new/dist/quill.snow.css';

import type { InternalCaseDetail } from '@/features/internal/api/internalCaseApi';
import {
  createCaseNote,
  listCaseNotes,
  updateCaseNote,
  type CaseNoteSummary,
} from '@/features/internal/api/internalNotesApi';
import { canEditCaseNotes } from '@/features/internal/internalCaseAccess';
import { formatInternalDate } from '@/features/internal/internalCaseUi';
import { SectionLabel } from '@/shared/components/SectionLabel';
import { apiErrorMessage } from '@/shared/api/apiError';

const COPY = {
  title: 'Ghi chú nội bộ',
  empty: 'Chưa có ghi chú nội bộ.',
  create: 'Tạo ghi chú mới',
  save: 'Lưu',
  saving: 'Đang lưu…',
  history: 'Lịch sử phiên bản',
  loadError: 'Không thể tải ghi chú.',
  saveSuccess: 'Đã lưu ghi chú',
  saveError: 'Lưu ghi chú thất bại.',
  readOnly: 'Vụ việc đã đóng — chỉ xem lịch sử.',
  placeholder: 'Nhập ghi chú nội bộ…',
  emptyBody: 'Nội dung ghi chú không được để trống.',
} as const;

const QUILL_MODULES = {
  toolbar: [
    ['bold', 'italic', 'underline'],
    [{ list: 'ordered' }, { list: 'bullet' }],
    ['link'],
    ['clean'],
  ],
};

function isCaseClosed(detail: InternalCaseDetail): boolean {
  return detail.status === 'RESOLVED' || detail.status === 'SPAM';
}

function sanitizeHtml(html: string): string {
  return DOMPurify.sanitize(html, {
    ADD_ATTR: ['target', 'rel'],
  });
}

function hasVisibleNoteText(html: string): boolean {
  return DOMPurify.sanitize(html, { ALLOWED_TAGS: [] }).trim().length > 0;
}

function apiMessage(err: unknown): string {
  return apiErrorMessage(err, COPY.saveError);
}

type CaseNotesPanelProps = {
  caseId: string;
  detail: InternalCaseDetail;
  currentUserId: string | null;
  editMode: boolean;
  onUpdated: () => void;
  onOpenVersionHistory: (noteId: string, highlightVersion?: number) => void;
};

export function CaseNotesPanel({
  caseId,
  detail,
  currentUserId,
  editMode,
  onUpdated,
  onOpenVersionHistory,
}: CaseNotesPanelProps) {
  const [notes, setNotes] = useState<CaseNoteSummary[]>([]);
  const [loading, setLoading] = useState(true);
  const [loadError, setLoadError] = useState<string | null>(null);
  const [drafts, setDrafts] = useState<Record<string, string>>({});
  const [savingId, setSavingId] = useState<string | null>(null);
  const [creating, setCreating] = useState(false);
  const [newDraft, setNewDraft] = useState('');

  const canEdit = canEditCaseNotes(detail, currentUserId) && !isCaseClosed(detail) && editMode;

  const loadNotes = useCallback(() => {
    setLoading(true);
    setLoadError(null);
    void listCaseNotes(caseId)
      .then((items) => {
        setNotes(items);
        setDrafts(
          Object.fromEntries(items.map((n) => [n.id, n.bodyHtml])),
        );
      })
      .catch(() => setLoadError(COPY.loadError))
      .finally(() => setLoading(false));
  }, [caseId]);

  useEffect(() => {
    loadNotes();
  }, [loadNotes]);

  async function handleSave(noteId: string) {
    const bodyHtml = drafts[noteId] ?? '';
    if (!hasVisibleNoteText(bodyHtml)) {
      toast.error(COPY.emptyBody);
      return;
    }
    setSavingId(noteId);
    try {
      await updateCaseNote(caseId, noteId, bodyHtml);
      toast.success(COPY.saveSuccess);
      loadNotes();
      onUpdated();
    } catch (err) {
      toast.error(apiMessage(err));
    } finally {
      setSavingId(null);
    }
  }

  async function handleCreate() {
    if (!hasVisibleNoteText(newDraft)) {
      toast.error(COPY.emptyBody);
      return;
    }
    setCreating(true);
    try {
      await createCaseNote(caseId, newDraft);
      toast.success(COPY.saveSuccess);
      setNewDraft('');
      loadNotes();
      onUpdated();
    } catch (err) {
      toast.error(apiMessage(err));
    } finally {
      setCreating(false);
    }
  }

  return (
    <section className="rounded-lg border border-border bg-card p-4 space-y-3">
      <SectionLabel>{COPY.title}</SectionLabel>

      {!canEdit && isCaseClosed(detail) && (
        <p className="text-xs text-muted-foreground">{COPY.readOnly}</p>
      )}

      {loading && (
        <div className="flex justify-center py-4">
          <Loader2 className="h-5 w-5 animate-spin text-muted-foreground" />
        </div>
      )}

      {loadError && <p className="text-sm text-red-600">{loadError}</p>}

      {!loading && !loadError && notes.length === 0 && (
        <p className="text-sm text-muted-foreground">{COPY.empty}</p>
      )}

      {!loading &&
        notes.map((note) => (
          <article key={note.id} className="rounded-md border border-border bg-canvas p-3 space-y-2">
            <div className="flex flex-wrap items-center gap-2 text-[11px] text-muted-foreground">
              <span>v{note.currentVersion}</span>
              <span>{note.editedByUsername}</span>
              <span>{formatInternalDate(note.editedAt)}</span>
              <button
                type="button"
                onClick={() => onOpenVersionHistory(note.id)}
                className="ml-auto inline-flex items-center gap-1 text-primary hover:underline"
              >
                <History className="h-3 w-3" />
                {COPY.history}
              </button>
            </div>

            {canEdit ? (
              <>
                <ReactQuill
                  theme="snow"
                  value={drafts[note.id] ?? note.bodyHtml}
                  onChange={(value) =>
                    setDrafts((prev) => ({ ...prev, [note.id]: value }))
                  }
                  modules={QUILL_MODULES}
                  placeholder={COPY.placeholder}
                  className="bg-card [&_.ql-container]:min-h-[100px] [&_.ql-editor]:text-sm"
                />
                <button
                  type="button"
                  disabled={savingId === note.id}
                  onClick={() => void handleSave(note.id)}
                  className="rounded bg-primary px-3 py-1.5 text-xs text-primary-foreground hover:bg-primary/90 disabled:opacity-50"
                >
                  {savingId === note.id ? COPY.saving : COPY.save}
                </button>
              </>
            ) : (
              <div
                className="prose prose-sm max-w-none text-[13px] text-foreground/90"
                dangerouslySetInnerHTML={{ __html: sanitizeHtml(note.bodyHtml) }}
              />
            )}
          </article>
        ))}

      {canEdit && (
        <div className="rounded-md border border-dashed border-border p-3 space-y-2">
          <p className="text-xs font-medium text-muted-foreground">{COPY.create}</p>
          <ReactQuill
            theme="snow"
            value={newDraft}
            onChange={setNewDraft}
            modules={QUILL_MODULES}
            placeholder={COPY.placeholder}
            className="bg-card [&_.ql-container]:min-h-[80px] [&_.ql-editor]:text-sm"
          />
          <button
            type="button"
            disabled={creating || !hasVisibleNoteText(newDraft)}
            onClick={() => void handleCreate()}
            className="inline-flex items-center gap-1.5 rounded bg-primary px-3 py-1.5 text-xs text-primary-foreground hover:bg-primary/90 disabled:opacity-50"
          >
            {creating ? (
              <Loader2 className="h-3 w-3 animate-spin" />
            ) : (
              <Plus className="h-3 w-3" />
            )}
            {creating ? COPY.saving : COPY.create}
          </button>
        </div>
      )}
    </section>
  );
}
