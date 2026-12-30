import { useCallback, useEffect, useRef, useState } from 'react';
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
import { formatDateTime } from '@/shared/formatDateTime';
import { SectionLabel } from '@/shared/components/SectionLabel';
import { apiErrorMessage } from '@/shared/api/apiError';
import { Box, Tab, Tabs } from '@mui/material';

const NEW_NOTE_TAB = '__new__';

const COPY = {
  title: 'Ghi chú nội bộ',
  empty: 'Chưa có ghi chú nội bộ.',
  noteTabLabel: 'Ghi chú',
  newTabLabel: 'Mới',
  create: 'Tạo',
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
  /** Bumped by the parent after a deferred live reload is flushed; not tied to detail refetches. */
  reloadToken?: number;
};

export function CaseNotesPanel({
  caseId,
  detail,
  currentUserId,
  editMode,
  onUpdated,
  onOpenVersionHistory,
  reloadToken = 0,
}: CaseNotesPanelProps) {
  const [notes, setNotes] = useState<CaseNoteSummary[]>([]);
  const [loading, setLoading] = useState(true);
  const [loadError, setLoadError] = useState<string | null>(null);
  const [drafts, setDrafts] = useState<Record<string, string>>({});
  const [savingId, setSavingId] = useState<string | null>(null);
  const [creating, setCreating] = useState(false);
  const [newDraft, setNewDraft] = useState('');
  const [activeTab, setActiveTab] = useState<string | null>(null);
  const hasLoadedNotesRef = useRef(false);

  const canEdit = canEditCaseNotes(detail, currentUserId) && !isCaseClosed(detail) && editMode;

  const loadNotes = useCallback(() => {
    if (!hasLoadedNotesRef.current) {
      setLoading(true);
    }
    setLoadError(null);
    return listCaseNotes(caseId)
      .then((items) => {
        setNotes(items);
        setDrafts(
          Object.fromEntries(items.map((n) => [n.id, n.bodyHtml])),
        );
        hasLoadedNotesRef.current = true;
      })
      .catch(() => setLoadError(COPY.loadError))
      .finally(() => setLoading(false));
  }, [caseId]);

  useEffect(() => {
    hasLoadedNotesRef.current = false;
    setLoading(true);
  }, [caseId]);

  useEffect(() => {
    loadNotes();
  }, [loadNotes, reloadToken]);

  useEffect(() => {
    if (activeTab && (notes.some((n) => n.id === activeTab) || (activeTab === NEW_NOTE_TAB && canEdit))) {
      return;
    }
    setActiveTab(notes[0]?.id ?? (canEdit ? NEW_NOTE_TAB : null));
  }, [notes, activeTab, canEdit]);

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
      const created = await createCaseNote(caseId, newDraft);
      toast.success(COPY.saveSuccess);
      setNewDraft('');
      await loadNotes();
      setActiveTab(created.id);
      onUpdated();
    } catch (err) {
      toast.error(apiMessage(err));
    } finally {
      setCreating(false);
    }
  }

  const hasAnyTabs = notes.length > 0 || canEdit;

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

      {!loading && !loadError && !hasAnyTabs && (
        <p className="text-sm text-muted-foreground">{COPY.empty}</p>
      )}

      {!loading && !loadError && hasAnyTabs && activeTab && (
        <Box>
          <Tabs
            value={activeTab}
            onChange={(_, value: string) => setActiveTab(value)}
            variant="scrollable"
            allowScrollButtonsMobile
          >
            {notes.map((note, index) => (
              <Tab key={note.id} value={note.id} label={`${COPY.noteTabLabel} ${index + 1}`} />
            ))}
            {canEdit && (
              <Tab
                value={NEW_NOTE_TAB}
                icon={<Plus className="h-3 w-3" />}
                iconPosition="start"
                label={COPY.newTabLabel}
              />
            )}
          </Tabs>

          {notes.map((note) => (
            activeTab === note.id ? (
            <div key={note.id} className="mt-3 space-y-2">
              <div className="flex flex-wrap items-center gap-2 text-[11px] text-muted-foreground">
                <span>v{note.currentVersion}</span>
                <span>{note.editedByUsername}</span>
                <span>{formatDateTime(note.editedAt)}</span>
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
            </div>
            ) : null
          ))}

          {canEdit && activeTab === NEW_NOTE_TAB && (
            <div className="mt-3 space-y-2">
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
        </Box>
      )}
    </section>
  );
}
