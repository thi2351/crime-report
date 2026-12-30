import { AlertCircle } from 'lucide-react';

const COPY = {
  title: 'Hồ sơ đã thay đổi',
  hint: 'Ghi chú chưa lưu vẫn hiển thị. Dữ liệu sẽ được tải lại sau khi bạn lưu ghi chú hoặc bấm Xong.',
} as const;

export function CaseChangedBanner() {
  return (
    <div
      className="mb-4 flex gap-2.5 rounded-md border border-amber-300/60 bg-amber-50 px-3.5 py-3 text-sm text-amber-950"
      role="status"
    >
      <AlertCircle className="mt-0.5 h-4 w-4 shrink-0 text-amber-700" aria-hidden />
      <div>
        <p className="font-medium">{COPY.title}</p>
        <p className="mt-0.5 text-[12.5px] text-amber-900/80">{COPY.hint}</p>
      </div>
    </div>
  );
}