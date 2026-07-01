import { AlertCircle } from 'lucide-react';

const COPY = {
  verifying: (name: string) => `Cán bộ ${name} đang xác minh hồ sơ này`,
  verifyingUnknown: 'Cán bộ khác đang xác minh hồ sơ này',
  readOnlyHint: 'Bạn có thể xem hồ sơ; các thao tác chỉnh sửa bị tạm khóa.',
} as const;

export function CaseLockBanner({
  lockedByOfficerName,
}: {
  lockedByOfficerName: string | null;
}) {
  const title = lockedByOfficerName
    ? COPY.verifying(lockedByOfficerName)
    : COPY.verifyingUnknown;

  return (
    <div
      className="mb-4 flex gap-2.5 rounded-md border border-amber-300/60 bg-amber-50 px-3.5 py-3 text-sm text-amber-950"
      role="status"
    >
      <AlertCircle className="mt-0.5 h-4 w-4 shrink-0 text-amber-700" aria-hidden />
      <div>
        <p className="font-medium">{title}</p>
        <p className="mt-0.5 text-[12.5px] text-amber-900/80">{COPY.readOnlyHint}</p>
      </div>
    </div>
  );
}
