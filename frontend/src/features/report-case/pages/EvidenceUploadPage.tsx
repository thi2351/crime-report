import { useCallback, useEffect, useRef, useState } from 'react';
import { useLocation, useNavigate } from 'react-router-dom';
import { Check, Loader2, Paperclip, AlertCircle, X, RotateCcw } from 'lucide-react';
import {
  cancelEvidenceUpload,
  cancelPendingUploadsByCaseCode,
  confirmEvidenceUpload,
  EvidencePutError,
  putEvidenceContent,
} from '@/features/evidence/api/evidenceApi';
import type { EvidenceUploadUrl } from '@/features/report-case/api/reportCaseApi';
import { readEvidenceId } from '@/features/evidence/api/evidenceApi';

type UploadLocationState = {
  caseCode: string;
  files: File[];
  evidenceUploadUrls: EvidenceUploadUrl[];
};

type SlotPhase = 'pending' | 'uploading' | 'putDone' | 'done' | 'error' | 'cancelled';

type UploadSlot = {
  evidenceId: string;
  uploadUrl: string;
  file: File;
  phase: SlotPhase;
  errorMessage: string | null;
};

const CONFIRM_ERROR = 'Xác nhận tải lên thất bại. Nhấn Thử lại để xác nhận lại.';
const PUT_ERROR = 'Tải tệp lên thất bại. Nhấn Thử lại.';

function putErrorMessage(err: unknown): string {
  if (err instanceof EvidencePutError) {
    if (err.status === 401) return 'Phiên đăng nhập hết hạn. Vui lòng đăng nhập lại.';
    if (err.status === 403) return 'Không có quyền tải tệp này.';
    if (err.status === 502 || err.status === 503) return 'Máy chủ chưa sẵn sàng. Đợi vài giây rồi thử lại.';
    return `${PUT_ERROR} (mã ${err.status})`;
  }
  return PUT_ERROR;
}

function buildInitialSlots(
  files: File[],
  evidenceUploadUrls: EvidenceUploadUrl[],
): UploadSlot[] {
  return files.map((file, i) => {
    const urlSlot = evidenceUploadUrls[i];
    return {
      evidenceId: readEvidenceId(urlSlot ?? {}),
      uploadUrl: urlSlot?.uploadUrl ?? '',
      file,
      phase: 'pending' as SlotPhase,
      errorMessage: null,
    };
  });
}

function isActiveOnServer(phase: SlotPhase): boolean {
  return phase === 'pending' || phase === 'uploading' || phase === 'putDone' || phase === 'error';
}

export function EvidenceUploadPage() {
  const navigate = useNavigate();
  const location = useLocation();
  const state = location.state as UploadLocationState | null;

  const abortControllers = useRef<Map<string, AbortController>>(new Map());
  const slotsRef = useRef<UploadSlot[]>([]);

  const [slots, setSlots] = useState<UploadSlot[]>(() =>
    state?.files && state.evidenceUploadUrls
      ? buildInitialSlots(state.files, state.evidenceUploadUrls)
      : [],
  );
  const [uploading, setUploading] = useState(false);
  const [skipping, setSkipping] = useState(false);
  const [bannerError, setBannerError] = useState<string | null>(null);

  useEffect(() => {
    slotsRef.current = slots;
  }, [slots]);

  const patchSlot = useCallback((index: number, patch: Partial<UploadSlot>) => {
    setSlots((prev) => {
      const next = [...prev];
      next[index] = { ...next[index], ...patch };
      slotsRef.current = next;
      return next;
    });
  }, []);

  if (!state?.caseCode || !state.files?.length || !state.evidenceUploadUrls?.length) {
    return (
      <div className="mx-auto max-w-lg px-4 py-6">
        <p className="text-sm text-red-600">Không có tệp đính kèm để tải lên.</p>
        <button
          type="button"
          onClick={() => navigate('/my-reports')}
          className="mt-4 text-sm text-primary underline"
        >
          Xem báo cáo của tôi
        </button>
      </div>
    );
  }

  const { caseCode } = state;

  const allDone =
    slots.length > 0 &&
    slots.every((s) => s.phase === 'done' || s.phase === 'cancelled');

  const hasUploadable = slots.some(
    (s) => s.phase === 'pending' || s.phase === 'putDone' || s.phase === 'error',
  );

  async function confirmSlot(index: number, evidenceId: string): Promise<boolean> {
    patchSlot(index, { phase: 'uploading', errorMessage: null });
    try {
      await confirmEvidenceUpload(evidenceId);
      patchSlot(index, { phase: 'done', errorMessage: null });
      return true;
    } catch {
      patchSlot(index, { phase: 'putDone', errorMessage: CONFIRM_ERROR });
      return false;
    }
  }

  async function runSlotUpload(index: number): Promise<boolean> {
    const slot = slotsRef.current[index];
    if (!slot?.evidenceId || !slot.uploadUrl) {
      return false;
    }

    if (slot.phase === 'done' || slot.phase === 'cancelled') {
      return true;
    }

    if (slot.phase === 'putDone') {
      return confirmSlot(index, slot.evidenceId);
    }

    if (slot.phase === 'pending' || slot.phase === 'error') {
      patchSlot(index, { phase: 'uploading', errorMessage: null });
      const controller = new AbortController();
      abortControllers.current.set(slot.evidenceId, controller);

      try {
        await putEvidenceContent(slot.uploadUrl, slot.file, controller.signal);
      } catch (err) {
        abortControllers.current.delete(slot.evidenceId);
        if (err instanceof Error && err.name === 'AbortError') {
          return false;
        }
        patchSlot(index, { phase: 'error', errorMessage: putErrorMessage(err) });
        return false;
      }

      abortControllers.current.delete(slot.evidenceId);
      patchSlot(index, { phase: 'putDone', errorMessage: null });
      return confirmSlot(index, slot.evidenceId);
    }

    return false;
  }

  async function handleUploadAll() {
    setUploading(true);
    setBannerError(null);

    let anyFailed = false;
    for (let i = 0; i < slotsRef.current.length; i++) {
      const phase = slotsRef.current[i].phase;
      if (phase === 'done' || phase === 'cancelled') {
        continue;
      }
      const ok = await runSlotUpload(i);
      if (!ok) {
        anyFailed = true;
      }
    }

    setUploading(false);
    if (anyFailed) {
      setBannerError('Một hoặc nhiều tệp chưa tải lên xong. Vui lòng thử lại từng tệp.');
    }
  }

  async function handleRetry(index: number) {
    setBannerError(null);
    setUploading(true);
    await runSlotUpload(index);
    setUploading(false);
  }

  async function handleCancelSlot(index: number) {
    const slot = slotsRef.current[index];
    if (!slot?.evidenceId || slot.phase === 'done' || slot.phase === 'cancelled') {
      return;
    }

    const controller = abortControllers.current.get(slot.evidenceId);
    if (controller) {
      controller.abort();
      abortControllers.current.delete(slot.evidenceId);
    }

    try {
      if (isActiveOnServer(slot.phase)) {
        await cancelEvidenceUpload(slot.evidenceId);
      }
    } catch {
      setBannerError('Không thể hủy tệp trên máy chủ. Vui lòng thử lại.');
      return;
    }

    patchSlot(index, { phase: 'cancelled', errorMessage: null });
  }

  async function handleUploadLater() {
    setSkipping(true);
    setBannerError(null);

    const pendingIds = slotsRef.current
      .filter((s) => isActiveOnServer(s.phase))
      .map((s) => s.evidenceId)
      .filter(Boolean);

    for (const id of pendingIds) {
      const controller = abortControllers.current.get(id);
      if (controller) {
        controller.abort();
        abortControllers.current.delete(id);
      }
    }

    try {
      if (pendingIds.length > 0) {
        await cancelPendingUploadsByCaseCode(caseCode, pendingIds);
      }
      navigate('/my-reports');
    } catch {
      setBannerError('Không thể hủy các tệp chờ tải lên. Vui lòng thử lại.');
      setSkipping(false);
    }
  }

  if (allDone) {
    const uploadedCount = slots.filter((s) => s.phase === 'done').length;
    return (
      <div className="mx-auto w-full max-w-lg px-4 py-6 space-y-5">
        <div className="rounded-lg border border-green-200 bg-green-50 p-6 text-center">
          <div className="mx-auto mb-3 flex h-14 w-14 items-center justify-center rounded-full bg-success">
            <Check className="h-7 w-7 text-white" />
          </div>
          <h2 className="text-xl font-semibold text-success mb-1">
            {uploadedCount > 0 ? 'Tải bằng chứng thành công' : 'Báo cáo đã được lưu'}
          </h2>
          <p className="text-sm text-gray-600">
            Mã báo cáo: {caseCode}
            {uploadedCount > 0 && ` · ${uploadedCount} tệp đã tải lên`}
          </p>
        </div>
        <button
          type="button"
          onClick={() => navigate('/my-reports')}
          className="h-12 w-full rounded-md bg-primary text-sm font-medium text-primary-foreground hover:bg-primary/90"
        >
          Xem báo cáo của tôi
        </button>
      </div>
    );
  }

  return (
    <div className="mx-auto w-full max-w-lg px-4 py-6 space-y-5">
      <h1 className="text-xl font-semibold text-primary">Tải bằng chứng</h1>
      <p className="text-sm text-gray-600">
        Báo cáo <span className="font-mono font-medium">{caseCode}</span> đã được tạo.
        Vui lòng tải lên {slots.filter((s) => s.phase !== 'cancelled').length} tệp đính kèm.
      </p>

      <ul className="space-y-2">
        {slots.map((slot, i) => (
          <li
            key={slot.evidenceId || `${slot.file.name}-${i}`}
            className="rounded-lg border border-border bg-card p-3 text-sm"
          >
            <div className="flex items-center gap-3">
              <Paperclip className="h-4 w-4 shrink-0 text-gray-400" />
              <span className="flex-1 truncate text-gray-800">{slot.file.name}</span>
              {slot.phase === 'uploading' && (
                <Loader2 className="h-4 w-4 animate-spin text-primary" />
              )}
              {slot.phase === 'done' && <Check className="h-4 w-4 text-success" />}
              {(slot.phase === 'error' || (slot.phase === 'putDone' && slot.errorMessage)) && (
                <AlertCircle className="h-4 w-4 text-red-500" />
              )}
              {slot.phase === 'cancelled' && (
                <span className="text-xs text-gray-400">Đã hủy</span>
              )}
            </div>

            {slot.errorMessage && (
              <p className="mt-2 text-xs text-red-600">{slot.errorMessage}</p>
            )}

            {(slot.phase === 'error' || slot.phase === 'putDone') && (
              <button
                type="button"
                onClick={() => handleRetry(i)}
                disabled={skipping}
                className="mt-2 inline-flex items-center gap-1 text-xs font-medium text-primary hover:underline disabled:opacity-50"
              >
                <RotateCcw className="h-3 w-3" />
                Thử lại
              </button>
            )}

            {slot.phase !== 'done' && slot.phase !== 'cancelled' && (
              <button
                type="button"
                onClick={() => handleCancelSlot(i)}
                disabled={slot.phase === 'uploading' || skipping}
                className="mt-2 ml-3 inline-flex items-center gap-1 text-xs font-medium text-gray-500 hover:text-red-600 disabled:opacity-50"
              >
                <X className="h-3 w-3" />
                Hủy tệp này
              </button>
            )}
          </li>
        ))}
      </ul>

      {bannerError && <p className="text-sm text-red-600">{bannerError}</p>}

      <div className="space-y-3">
        {hasUploadable && (
          <button
            type="button"
            onClick={handleUploadAll}
            disabled={uploading || skipping}
            className="h-12 w-full rounded-md bg-primary text-sm font-medium text-primary-foreground hover:bg-primary/90 disabled:opacity-60 flex items-center justify-center gap-2"
          >
            {uploading ? (
              <>
                <Loader2 className="h-4 w-4 animate-spin" />
                Đang tải lên...
              </>
            ) : (
              'Tải lên tất cả'
            )}
          </button>
        )}

        <button
          type="button"
          onClick={handleUploadLater}
          disabled={skipping}
          className="h-12 w-full rounded-md border border-border bg-card text-sm font-medium text-foreground/80 hover:bg-canvas disabled:opacity-60"
        >
          {skipping ? 'Đang xử lý...' : 'Tải lên sau'}
        </button>
      </div>
    </div>
  );
}
