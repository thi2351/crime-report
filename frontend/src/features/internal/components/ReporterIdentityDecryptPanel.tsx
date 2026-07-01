import { useState } from 'react';
import { Loader2, Shield } from 'lucide-react';
import { toast } from 'sonner';
import { decryptReporterIdentity } from '@/features/internal/api/internalCaseApi';
import { SectionLabel } from '@/shared/components/SectionLabel';
import { ApiError } from '@/shared/api/types';

const COPY = {
  title: 'Liên hệ người tố giác',
  explanation:
    'Thông tin liên hệ được mã hóa. Mỗi lần xem phải ghi lý do và được ghi nhật ký kiểm toán.',
  reasonLabel: 'Lý do cần liên hệ',
  reasonPlaceholder: 'Nhập lý do (tối thiểu 10 ký tự)',
  reasonTooShort: 'Lý do phải có ít nhất 10 ký tự.',
  reveal: 'Hiển thị liên hệ',
  revealing: 'Đang tải...',
  success: 'Đã ghi nhật ký kiểm toán. Thông tin liên hệ được hiển thị bên dưới.',
  forbidden: 'Bạn không có quyền xem thông tin liên hệ vụ việc này.',
  error: 'Không thể lấy thông tin liên hệ. Vui lòng thử lại.',
  name: 'Họ tên',
  phone: 'Điện thoại',
  email: 'Email',
  address: 'Địa chỉ',
  masked: '••••••••',
} as const;

const MIN_REASON_LENGTH = 10;

export function ReporterIdentityDecryptPanel({ caseId }: { caseId: string }) {
  const [reason, setReason] = useState('');
  const [reasonError, setReasonError] = useState<string | null>(null);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [contact, setContact] = useState<{
    fullName: string | null;
    phoneNumber: string | null;
    email: string | null;
    address: string | null;
  } | null>(null);

  async function handleReveal() {
    const trimmed = reason.trim();
    if (trimmed.length < MIN_REASON_LENGTH) {
      setReasonError(COPY.reasonTooShort);
      return;
    }
    setReasonError(null);
    setError(null);
    setLoading(true);
    try {
      const result = await decryptReporterIdentity(caseId, trimmed);
      setContact(result);
      toast.success(COPY.success);
    } catch (err) {
      setContact(null);
      if (err instanceof ApiError && err.status === 403) {
        setError(COPY.forbidden);
      } else {
        setError(err instanceof ApiError ? err.message : COPY.error);
      }
    } finally {
      setLoading(false);
    }
  }

  return (
    <section className="rounded-lg border border-border bg-card p-4">
      <div className="mb-3 flex items-center gap-2">
        <Shield className="h-4 w-4 text-primary" />
        <SectionLabel>{COPY.title}</SectionLabel>
      </div>
      <p className="mb-3 text-xs leading-relaxed text-muted-foreground">{COPY.explanation}</p>

      <label className="mb-1 block text-xs font-medium text-foreground/80">{COPY.reasonLabel}</label>
      <textarea
        value={reason}
        onChange={(e) => {
          setReason(e.target.value);
          if (reasonError) setReasonError(null);
        }}
        rows={3}
        placeholder={COPY.reasonPlaceholder}
        className="mb-1 w-full rounded-md border border-border bg-canvas px-3 py-2 text-sm"
      />
      {reasonError && <p className="mb-2 text-xs text-destructive">{reasonError}</p>}

      <button
        type="button"
        onClick={() => void handleReveal()}
        disabled={loading}
        className="mt-2 flex h-9 w-full items-center justify-center gap-2 rounded-md bg-primary text-sm font-medium text-primary-foreground hover:bg-primary/90 disabled:opacity-60"
      >
        {loading ? (
          <>
            <Loader2 className="h-4 w-4 animate-spin" />
            {COPY.revealing}
          </>
        ) : (
          COPY.reveal
        )}
      </button>

      {error && <p className="mt-3 text-xs text-destructive">{error}</p>}

      {contact ? (
        <dl className="mt-4 space-y-2 border-t border-border pt-3 text-sm">
          <div>
            <dt className="text-xs text-muted-foreground">{COPY.name}</dt>
            <dd>{contact.fullName ?? '—'}</dd>
          </div>
          <div>
            <dt className="text-xs text-muted-foreground">{COPY.phone}</dt>
            <dd>{contact.phoneNumber ?? '—'}</dd>
          </div>
          <div>
            <dt className="text-xs text-muted-foreground">{COPY.email}</dt>
            <dd>{contact.email ?? '—'}</dd>
          </div>
          <div>
            <dt className="text-xs text-muted-foreground">{COPY.address}</dt>
            <dd>{contact.address ?? '—'}</dd>
          </div>
        </dl>
      ) : (
        !error && (
          <p className="mt-3 text-xs text-muted-foreground">
            {COPY.name}: {COPY.masked}
          </p>
        )
      )}
    </section>
  );
}
