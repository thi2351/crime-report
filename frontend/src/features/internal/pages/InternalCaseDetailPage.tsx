import { useCallback, useEffect, useRef, useState } from 'react';
import { useNavigate, useParams, useSearchParams } from 'react-router-dom';
import { ArrowLeft, MapPin, Paperclip, ExternalLink, Upload, Loader2, AlertCircle } from 'lucide-react';
import { getAccessTokenSubject as getUserIdFromJwt } from '@/features/auth/jwtUtils';
import { getInternalCaseDetail, trueUrgencyAnswers, type InternalCaseDetail, type InternalEvidenceItem } from '@/features/internal/api/internalCaseApi';
import {
  canUploadEvidence,
  canAccessTransferTab,
  canResolveCloseCase,
  canSpamCloseCase,
  canReopenCase,
  canEditCaseNotes,
  canDecryptReporterIdentity,
} from '@/features/internal/internalCaseAccess';
import { CaseChangedBanner } from '@/features/internal/components/CaseChangedBanner';
import { CaseClaimBanner } from '@/features/internal/components/CaseClaimBanner';
import { CaseLockBanner } from '@/features/internal/components/CaseLockBanner';
import { CloseCaseDialog } from '@/features/internal/components/CloseCaseDialog';
import { ReopenCaseDialog } from '@/features/internal/components/ReopenCaseDialog';
import { SpamCloseDialog } from '@/features/internal/components/SpamCloseDialog';
import { CaseDetailHeader } from '@/features/internal/components/CaseDetailHeader';
import { CaseHistoryTab } from '@/features/internal/components/CaseHistoryTab';
import { CaseNotesPanel } from '@/features/internal/components/CaseNotesPanel';
import { ReporterIdentityDecryptPanel } from '@/features/internal/components/ReporterIdentityDecryptPanel';
import { CaseTeamPanel } from '@/features/internal/components/CaseTeamPanel';
import { CaseTransferTab } from '@/features/internal/components/CaseTransferTab';
import { NoteVersionHistoryDialog } from '@/features/internal/components/NoteVersionHistoryDialog';
import { useLiveNotifications } from '@/features/internal/hooks/useLiveNotifications';
import { useMyDutyShift } from '@/features/internal/hooks/useMyDutyShift';
import { useCaseLock } from '@/features/internal/hooks/useCaseLock';
import { initiateInternalEvidenceUpload, uploadInternalEvidenceContent } from '@/features/internal/api/internalEvidenceApi';
import { fetchEvidenceBlob } from '@/features/evidence/api/evidenceApi';
import { resolveLocationLabels } from '@/features/report-case/api/locationApi';
import { urgencyLabel, urgencyTinted } from '@/features/internal/internalCaseUi';
import { formatDateTime } from '@/shared/formatDateTime';
import { SectionLabel } from '@/shared/components/SectionLabel';
import { ApiError } from '@/shared/api/types';
import { Box, Tab, Tabs } from '@mui/material';

const COPY = {
  backToQueue: 'Quay lại hàng đợi',
  queueTitle: 'Hàng đợi vụ việc',
  forbidden: 'Bạn không có quyền xem vụ việc này.',
  loadError: 'Không thể tải chi tiết vụ việc.',
  silentReloadError: 'Không thể làm mới vụ việc. Đang hiển thị dữ liệu hiện tại.',
  notFound: 'Không tìm thấy vụ việc.',
  category: 'Danh mục',
  urgency: 'Mức độ khẩn',
  reportedAt: 'Tiếp nhận',
  occurredAt: 'Xảy ra',
  description: 'Mô tả',
  locationLoading: 'Đang tải địa điểm...',
  happeningNow: 'Vừa xảy ra',
  hasWeapon: 'Có vũ khí',
  hasInjuredPeople: 'Có người bị thương',
  evidenceTitle: 'Bằng chứng',
  handlingUnit: 'Đơn vị xử lý',
  receivingUnit: 'Đơn vị tiếp nhận',
  tabInfo: 'Thông tin',
  tabTransfer: 'Chuyển giao',
  tabHistory: 'Lịch sử',
  transferTabDisabled: 'Bạn không có quyền chuyển giao vụ việc này.',
  viewEvidence: 'Xem',
  fileOpenError: 'Không thể mở tệp',
  uploadSectionTitle: 'Tải bằng chứng',
  shareWithReporter: 'Chia sẻ với người báo cáo',
  uploadButton: 'Tải lên',
  uploadSuccess: 'Đã tải bằng chứng lên',
  uploadError: 'Tải bằng chứng thất bại. Thử lại.',
  visibilityInternal: 'Nội bộ',
  visibilityShared: 'Chia sẻ với dân',
  pickFiles: 'Chọn tệp',
  closeResolved: 'Đóng hồ sơ',
  markSpam: 'Tin giả',
  reopen: 'Mở lại',
  editRecord: 'Sửa hồ sơ',
  editModeDone: 'Xong',
} as const;

const DETAIL_TABS = ['info', 'transfer', 'history'] as const;
type DetailTab = (typeof DETAIL_TABS)[number];

function isDetailTab(value: string | null): value is DetailTab {
  return DETAIL_TABS.includes(value as DetailTab);
}

const UPLOAD_STATUS_LABELS: Record<string, string> = {
  PendingUpload: 'Chờ tải lên',
  Uploaded: 'Đã tải lên',
  Expired: 'Hết hạn',
  Deleted: 'Đã xóa',
};

function InternalEvidenceViewRow({ item }: { item: InternalEvidenceItem }) {
  const [loadingPreview, setLoadingPreview] = useState(false);
  const [viewError, setViewError] = useState<string | null>(null);
  const canView = item.uploadStatus === 'Uploaded' && Boolean(item.evidenceId);

  async function openEvidence() {
    if (!canView || loadingPreview) return;
    setViewError(null);
    setLoadingPreview(true);
    try {
      const blob = await fetchEvidenceBlob(item.evidenceId, { audience: 'internal' });
      const url = URL.createObjectURL(blob);
      window.open(url, '_blank', 'noopener,noreferrer');
      window.setTimeout(() => URL.revokeObjectURL(url), 60_000);
    } catch {
      setViewError(COPY.fileOpenError);
    } finally {
      setLoadingPreview(false);
    }
  }

  return (
    <li className="rounded-md border border-border bg-canvas p-3 space-y-2">
      <div className="flex items-center gap-2 text-sm">
        <Paperclip className="h-4 w-4 text-muted-foreground shrink-0" />
        <span className="flex-1 truncate text-foreground/80">{item.fileName}</span>
        <span className="text-xs text-muted-foreground shrink-0">{uploadStatusLabel(item.uploadStatus)}</span>
        <span className="text-xs text-muted-foreground shrink-0 rounded border border-border bg-card px-1.5 py-0.5">
          {visibilityLabel(item)}
        </span>
        {canView && (
          <button
            type="button"
            onClick={() => void openEvidence()}
            disabled={loadingPreview}
            className="inline-flex items-center gap-1 text-xs text-primary hover:underline shrink-0 disabled:opacity-50"
          >
            {loadingPreview ? (
              <Loader2 className="h-3 w-3 animate-spin" />
            ) : (
              <ExternalLink className="h-3 w-3" />
            )}
            {COPY.viewEvidence}
          </button>
        )}
      </div>
      {viewError && <p className="text-xs text-red-600">{viewError}</p>}
    </li>
  );
}

function uploadStatusLabel(status: string): string {
  return UPLOAD_STATUS_LABELS[status] ?? status;
}

function visibilityLabel(item: InternalEvidenceItem): string {
  return item.visibleToCitizen ? COPY.visibilityShared : COPY.visibilityInternal;
}

function InternalEvidenceUploadPanel({
  caseId,
  visibleToCitizen,
  onVisibleToCitizenChange,
  onUploaded,
}: {
  caseId: string;
  visibleToCitizen: boolean;
  onVisibleToCitizenChange: (value: boolean) => void;
  onUploaded: () => void;
}) {
  const fileInputRef = useRef<HTMLInputElement>(null);
  const [uploading, setUploading] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [success, setSuccess] = useState<string | null>(null);

  async function handleFiles(files: FileList | null) {
    if (!files || files.length === 0 || uploading) return;
    setError(null);
    setSuccess(null);
    setUploading(true);
    const fileArray = Array.from(files);
    let confirmedCount = 0;
    try {
      const initiate = await initiateInternalEvidenceUpload(
        caseId,
        visibleToCitizen,
        fileArray.map((f) => ({
          fileName: f.name,
          mimeType: f.type || 'application/octet-stream',
          fileSize: f.size,
        })),
      );
      for (let i = 0; i < fileArray.length; i++) {
        const slot = initiate.uploadUrls[i];
        if (!slot) continue;
        await uploadInternalEvidenceContent(slot.uploadUrl, fileArray[i], slot.evidenceId);
        confirmedCount++;
      }
      setSuccess(COPY.uploadSuccess);
      if (fileInputRef.current) fileInputRef.current.value = '';
      onUploaded();
    } catch {
      if (confirmedCount > 0) {
        setError(`Đã tải ${confirmedCount} tệp; một số tệp thất bại.`);
        if (fileInputRef.current) fileInputRef.current.value = '';
        onUploaded();
      } else {
        setError(COPY.uploadError);
      }
    } finally {
      setUploading(false);
    }
  }

  return (
    <section className="rounded-lg border border-border bg-card p-4 space-y-3">
      <SectionLabel>{COPY.uploadSectionTitle}</SectionLabel>
      <label className="flex items-center gap-2 text-sm text-foreground/80 cursor-pointer">
        <input
          type="checkbox"
          checked={visibleToCitizen}
          onChange={(e) => onVisibleToCitizenChange(e.target.checked)}
          disabled={uploading}
          className="rounded border-input"
        />
        {COPY.shareWithReporter}
      </label>
      <div className="flex flex-wrap items-center gap-2">
        <input
          ref={fileInputRef}
          type="file"
          multiple
          className="hidden"
          onChange={(e) => void handleFiles(e.target.files)}
        />
        <button
          type="button"
          disabled={uploading}
          onClick={() => fileInputRef.current?.click()}
          className="inline-flex items-center gap-2 rounded bg-primary px-3 py-2 text-sm text-primary-foreground hover:bg-primary/90 disabled:opacity-50"
        >
          {uploading ? <Loader2 className="h-4 w-4 animate-spin" /> : <Upload className="h-4 w-4" />}
          {uploading ? COPY.uploadButton + '…' : COPY.pickFiles}
        </button>
      </div>
      {success && <p className="text-sm text-green-700">{success}</p>}
      {error && (
        <p className="text-sm text-red-600 flex items-center gap-1">
          <AlertCircle className="h-4 w-4 shrink-0" />
          {error}
        </p>
      )}
    </section>
  );
}

export function InternalCaseDetailPage() {
  const { caseId } = useParams<{ caseId: string }>();
  const navigate = useNavigate();
  const [searchParams, setSearchParams] = useSearchParams();
  const currentUserId = getUserIdFromJwt();
  const canDecryptIdentity = canDecryptReporterIdentity();
  const { duty, loading: dutyLoading } = useMyDutyShift();
  const [editMode, setEditMode] = useState(false);
  const caseLock = useCaseLock(caseId, currentUserId, editMode);
  const [detail, setDetail] = useState<InternalCaseDetail | null>(null);
  const [locationLabel, setLocationLabel] = useState<string | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [reloadNotice, setReloadNotice] = useState<string | null>(null);
  const [shareWithReporter, setShareWithReporter] = useState(false);
  const [versionHistoryOpen, setVersionHistoryOpen] = useState(false);
  const [versionHistoryNoteId, setVersionHistoryNoteId] = useState<string | null>(null);
  const [versionHistoryHighlight, setVersionHistoryHighlight] = useState<number | null>(null);
  const [closeDialogOpen, setCloseDialogOpen] = useState(false);
  const [spamDialogOpen, setSpamDialogOpen] = useState(false);
  const [reopenDialogOpen, setReopenDialogOpen] = useState(false);
  const [pendingLiveReload, setPendingLiveReload] = useState(false);
  const [notesReloadToken, setNotesReloadToken] = useState(0);
  const editModeRef = useRef(editMode);
  editModeRef.current = editMode;

  useEffect(() => {
    setEditMode(false);
    setPendingLiveReload(false);
    setNotesReloadToken(0);
    setReloadNotice(null);
  }, [caseId]);

  useEffect(() => {
    if (editMode && caseLock.readOnlyLock) {
      setEditMode(false);
    }
  }, [editMode, caseLock.readOnlyLock]);

  function openVersionHistory(noteId: string, highlightVersion?: number) {
    setVersionHistoryNoteId(noteId);
    setVersionHistoryHighlight(highlightVersion ?? null);
    setVersionHistoryOpen(true);
  }

  const tabParam = searchParams.get('tab');
  const activeTab: DetailTab = isDetailTab(tabParam) ? tabParam : 'info';

  function setActiveTab(tab: DetailTab) {
    setSearchParams(tab === 'info' ? {} : { tab }, { replace: true });
  }

  const applyDetailError = useCallback((err: unknown) => {
    if (err instanceof ApiError && err.status === 403) {
      setError(COPY.forbidden);
    } else if (err instanceof ApiError && err.status === 404) {
      setError(COPY.notFound);
    } else {
      setError(COPY.loadError);
    }
  }, []);

  const silentReloadDetail = useCallback((id: string) => {
    return getInternalCaseDetail(id)
      .then((d) => {
        setDetail(d);
        setError(null);
        setReloadNotice(null);
      })
      .catch(() => {
        setReloadNotice(COPY.silentReloadError);
      });
  }, []);

  const loadDetail = useCallback((id: string) => {
    setLoading(true);
    setError(null);
    setReloadNotice(null);
    return getInternalCaseDetail(id)
      .then((d) => {
        setDetail(d);
        setLoading(false);
      })
      .catch((err) => {
        applyDetailError(err);
        setLoading(false);
      });
  }, [applyDetailError]);

  const flushPendingLiveReload = useCallback(async () => {
    if (!caseId) return;
    await silentReloadDetail(caseId);
    setPendingLiveReload(false);
    setNotesReloadToken((t) => t + 1);
  }, [caseId, silentReloadDetail]);

  const handleLiveRefresh = useCallback(() => {
    if (!caseId) return;
    if (editModeRef.current) {
      setPendingLiveReload(true);
      return;
    }
    void silentReloadDetail(caseId);
    setNotesReloadToken((t) => t + 1);
  }, [caseId, silentReloadDetail]);

  const handleNotesUpdated = useCallback(() => {
    if (!caseId) return;
    if (pendingLiveReload) {
      void flushPendingLiveReload();
      return;
    }
    void loadDetail(caseId);
  }, [caseId, pendingLiveReload, flushPendingLiveReload, loadDetail]);

  useEffect(() => {
    if (editMode || !pendingLiveReload || !caseId) return;
    void flushPendingLiveReload();
  }, [editMode, pendingLiveReload, caseId, flushPendingLiveReload]);

  useLiveNotifications(
    (event) => {
      if (!caseId || event.caseId !== caseId) return;
      handleLiveRefresh();
    },
    Boolean(caseId),
    () => {
      handleLiveRefresh();
    },
  );

  useEffect(() => {
    if (!caseId) return;
    void loadDetail(caseId);
  }, [caseId, loadDetail]);

  useEffect(() => {
    if (!detail?.location.provinceCode || !detail.location.wardCode) {
      setLocationLabel(null);
      return;
    }
    let cancelled = false;
    resolveLocationLabels(detail.location.provinceCode, detail.location.wardCode)
      .then((labels) => {
        if (!cancelled) {
          setLocationLabel(`${labels.wardName}, ${labels.provinceName}`);
        }
      })
      .catch(() => {
        if (!cancelled) {
          setLocationLabel(`${detail.location.wardCode}, ${detail.location.provinceCode}`);
        }
      });
    return () => {
      cancelled = true;
    };
  }, [detail]);

  if (loading) {
    return (
      <div className="mx-auto max-w-[900px] px-6 py-8 animate-pulse space-y-4">
        <div className="h-6 w-48 rounded bg-border" />
        <div className="h-32 rounded bg-border" />
      </div>
    );
  }

  if (error || !detail) {
    return (
      <div className="mx-auto max-w-[900px] px-6 py-8">
        <button
          type="button"
          onClick={() => navigate('/internal/cases')}
          className="mb-4 flex items-center gap-1 text-sm text-primary hover:underline"
        >
          <ArrowLeft className="h-4 w-4" />
          {COPY.backToQueue}
        </button>
        <p className="text-red-600">{error ?? COPY.notFound}</p>
      </div>
    );
  }

  const canAccessTransfer = canAccessTransferTab(detail, currentUserId) && !caseLock.readOnlyLock;
  const showResolveClose = canResolveCloseCase(detail, currentUserId) && !caseLock.readOnlyLock;
  const showSpamClose = canSpamCloseCase(detail, currentUserId) && !caseLock.readOnlyLock;
  const showReopen = canReopenCase(detail, currentUserId) && !caseLock.readOnlyLock;
  const showEditToggle = canEditCaseNotes(detail, currentUserId) && !caseLock.readOnlyLock;

  return (
    <div className="mx-auto max-w-[900px] px-6 py-6 pb-20">
      <button
        type="button"
        onClick={() => navigate('/internal/cases')}
        className="mb-4 flex items-center gap-1.5 text-[12.5px] font-medium text-muted-foreground hover:text-foreground"
      >
        <ArrowLeft className="h-3.5 w-3.5" />
        {COPY.queueTitle}
      </button>

      <CaseDetailHeader detail={detail} duty={duty} dutyLoading={dutyLoading} />

      {caseLock.readOnlyLock && (
        <CaseLockBanner lockedByOfficerName={caseLock.lockedByOfficerName} />
      )}

      {pendingLiveReload && <CaseChangedBanner />}

      {reloadNotice && (
        <p className="mb-4 flex items-center gap-1.5 text-sm text-amber-800" role="status">
          <AlertCircle className="h-4 w-4 shrink-0" aria-hidden />
          {reloadNotice}
        </p>
      )}

      {(showEditToggle || showResolveClose || showSpamClose || showReopen) && caseId && (
        <div className="mb-4 flex flex-wrap gap-2">
          {showEditToggle && (
            <button
              type="button"
              onClick={() => setEditMode((v) => !v)}
              className="rounded border border-border px-3 py-2 text-sm hover:bg-canvas"
            >
              {editMode ? COPY.editModeDone : COPY.editRecord}
            </button>
          )}
          {showResolveClose && (
            <button
              type="button"
              onClick={() => setCloseDialogOpen(true)}
              className="rounded bg-primary px-3 py-2 text-sm text-primary-foreground hover:bg-primary/90"
            >
              {COPY.closeResolved}
            </button>
          )}
          {showSpamClose && (
            <button
              type="button"
              onClick={() => setSpamDialogOpen(true)}
              className="rounded border border-destructive/30 bg-destructive/10 px-3 py-2 text-sm text-destructive hover:bg-destructive/15"
            >
              {COPY.markSpam}
            </button>
          )}
          {showReopen && (
            <button
              type="button"
              onClick={() => setReopenDialogOpen(true)}
              className="rounded border border-border px-3 py-2 text-sm hover:bg-canvas"
            >
              {COPY.reopen}
            </button>
          )}
        </div>
      )}

      {caseId && (
        <div className="mb-4">
          <CaseClaimBanner
            caseId={caseId}
            detail={detail}
            duty={duty}
            dutyLoading={dutyLoading}
            mutationsDisabled={caseLock.readOnlyLock}
            onClaimed={(updated) => setDetail(updated)}
          />
        </div>
      )}

      <Box sx={{ mb: 2, borderBottom: 1, borderColor: 'divider' }}>
        <Tabs
          value={activeTab}
          onChange={(_, value: DetailTab) => setActiveTab(value)}
        >
          <Tab value="info" label={COPY.tabInfo} />
          <Tab
            value="transfer"
            label={COPY.tabTransfer}
            disabled={!canAccessTransfer}
            title={!canAccessTransfer ? COPY.transferTabDisabled : undefined}
          />
          <Tab value="history" label={COPY.tabHistory} />
        </Tabs>
      </Box>

        {activeTab === 'info' && (
          <>
          <div className="grid grid-cols-1 items-start gap-3.5 lg:grid-cols-[1fr_268px]">
            <div className="flex flex-col gap-3">
              <section className="rounded-lg border border-border bg-card p-5">
                <div className="mb-4 grid grid-cols-2 gap-3.5 text-sm">
                  <div>
                    <SectionLabel>{COPY.category}</SectionLabel>
                    <p className="text-sm font-semibold">{detail.categoryName}</p>
                  </div>
                  <div>
                    <SectionLabel>{COPY.urgency}</SectionLabel>
                    <p className="text-sm font-semibold" style={{ color: urgencyTinted(detail.urgencyLevel).color }}>
                      {urgencyLabel(detail.urgencyLevel)}
                    </p>
                  </div>
                  <div>
                    <SectionLabel>{COPY.reportedAt}</SectionLabel>
                    <p className="text-[13px] font-medium">{formatDateTime(detail.reportedAt)}</p>
                  </div>
                  {detail.occurredAt && (
                    <div>
                      <SectionLabel>{COPY.occurredAt}</SectionLabel>
                      <p className="text-[13px] font-medium">{formatDateTime(detail.occurredAt)}</p>
                    </div>
                  )}
                </div>

                {trueUrgencyAnswers(detail.urgencyAnswers).length > 0 && (
                  <div className="mb-4 flex flex-wrap gap-1.5">
                    {trueUrgencyAnswers(detail.urgencyAnswers).map((answer) => (
                      <span
                        key={answer.code}
                        className={
                          answer.code === 'IS_HAPPENING_NOW'
                            ? 'inline-flex h-6 items-center rounded border border-destructive/15 bg-red-50 px-2 text-[11.5px] font-semibold text-destructive'
                            : 'inline-flex h-6 items-center rounded border border-warning/15 bg-orange-50 px-2 text-[11.5px] font-semibold text-warning'
                        }>
                        {answer.label}
                      </span>
                    ))}
                  </div>
                )}

                <SectionLabel>{COPY.description}</SectionLabel>
                <p className="text-[13.5px] leading-relaxed text-foreground/80 whitespace-pre-wrap">
                  {detail.description}
                </p>
              </section>

              <section className="rounded-lg border border-border bg-card p-4">
                <SectionLabel>Địa điểm</SectionLabel>
                <div className="flex items-start gap-2.5">
                  <div className="mt-0.5 flex h-7 w-7 shrink-0 items-center justify-center rounded-md bg-canvas">
                    <MapPin className="h-3 w-3 text-ink-secondary" />
                  </div>
                  <div>
                    <p className="text-[13.5px] font-medium">{locationLabel ?? COPY.locationLoading}</p>
                    {detail.location.addressText && (
                      <p className="mt-0.5 text-[12.5px] text-muted-foreground">
                        {detail.location.addressText}
                      </p>
                    )}
                  </div>
                </div>
              </section>

              {(detail.handlingUnitName || detail.receivingUnitName) && (
                <section className="rounded-lg border border-border bg-card p-4">
                  <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
                    {detail.handlingUnitName && (
                      <div>
                        <SectionLabel>{COPY.handlingUnit}</SectionLabel>
                        <p className="text-[13px] font-medium">{detail.handlingUnitName}</p>
                      </div>
                    )}
                    {detail.receivingUnitName && (
                      <div>
                        <SectionLabel>{COPY.receivingUnit}</SectionLabel>
                        <p className="text-[13px] font-medium">{detail.receivingUnitName}</p>
                      </div>
                    )}
                  </div>
                </section>
              )}

              {detail.evidence.length > 0 && (
                <section className="rounded-lg border border-border bg-card p-4">
                  <SectionLabel>
                    {COPY.evidenceTitle} ({detail.evidenceSummary.uploaded}/{detail.evidenceSummary.totalFiles})
                  </SectionLabel>
                  <ul className="space-y-2">
                    {detail.evidence.map((e) => (
                      <InternalEvidenceViewRow key={e.id} item={e} />
                    ))}
                  </ul>
                </section>
              )}

              {caseId && detail && canUploadEvidence(detail, currentUserId) && (
                <InternalEvidenceUploadPanel
                  caseId={caseId}
                  visibleToCitizen={shareWithReporter}
                  onVisibleToCitizenChange={setShareWithReporter}
                  onUploaded={() => void loadDetail(caseId)}
                />
              )}

              {caseId && detail && (
                <CaseNotesPanel
                  caseId={caseId}
                  detail={detail}
                  currentUserId={currentUserId}
                  editMode={editMode}
                  reloadToken={notesReloadToken}
                  onUpdated={handleNotesUpdated}
                  onOpenVersionHistory={openVersionHistory}
                />
              )}
            </div>

            <div className="flex flex-col gap-3">
              {caseId && canDecryptIdentity && <ReporterIdentityDecryptPanel caseId={caseId} />}
              {caseId && (
                <CaseTeamPanel
                  caseId={caseId}
                  detail={detail}
                  mutationsDisabled={caseLock.readOnlyLock}
                  onUpdated={() => void loadDetail(caseId)}
                />
              )}
            </div>
          </div>
          </>
        )}

        {activeTab === 'transfer' && caseId && (
            <CaseTransferTab
              caseId={caseId}
              detail={detail}
              currentUserId={currentUserId}
              onSuccess={() => void loadDetail(caseId)}
            />
        )}

        {activeTab === 'history' && (
          <CaseHistoryTab detail={detail} onViewNoteVersion={openVersionHistory} />
        )}

      {caseId && (
        <NoteVersionHistoryDialog
          open={versionHistoryOpen}
          onOpenChange={setVersionHistoryOpen}
          caseId={caseId}
          noteId={versionHistoryNoteId}
          highlightVersion={versionHistoryHighlight}
        />
      )}

      {caseId && detail && (
        <>
          <CloseCaseDialog
            open={closeDialogOpen}
            onOpenChange={setCloseDialogOpen}
            caseId={caseId}
            detail={detail}
            lockToken={caseLock.lockToken}
            onSuccess={() => void loadDetail(caseId)}
          />
          <SpamCloseDialog
            open={spamDialogOpen}
            onOpenChange={setSpamDialogOpen}
            caseId={caseId}
            detail={detail}
            lockToken={caseLock.lockToken}
            onSuccess={() => void loadDetail(caseId)}
          />
          <ReopenCaseDialog
            open={reopenDialogOpen}
            onOpenChange={setReopenDialogOpen}
            caseId={caseId}
            detail={detail}
            lockToken={caseLock.lockToken}
            onSuccess={() => void loadDetail(caseId)}
          />
        </>
      )}
    </div>
  );
}
