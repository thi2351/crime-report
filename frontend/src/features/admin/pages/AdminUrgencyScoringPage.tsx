import { useEffect, useState } from 'react';

import {
  getUrgencyScoringConfig,
  updateUrgencyScoringConfig,
  type UrgencyScoringConfig,
} from '@/features/admin/api/adminUrgencyScoringApi';
import { ApiError } from '@/shared/api/types';
import {
  AppAlert,
  AppButton,
  AppPageHeader,
  AppSectionCard,
  AppTextField,
} from '@/shared/components/app';

type FormState = UrgencyScoringConfig;

const DEFAULT_FORM: FormState = {
  thresholdCritical: 80,
  thresholdHigh: 50,
  thresholdMedium: 25,
};

function extractApiError(err: unknown): string {
  if (err instanceof ApiError) {
    return err.status === 403
      ? 'Bạn không có quyền cấu hình chấm điểm nguy cấp.'
      : (err.problem.detail ?? err.message);
  }
  return 'Đã xảy ra lỗi không mong muốn.';
}

export function AdminUrgencyScoringPage() {
  const [form, setForm] = useState<FormState>(DEFAULT_FORM);
  const [loading, setLoading] = useState(true);
  const [loadError, setLoadError] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);
  const [saveError, setSaveError] = useState<string | null>(null);
  const [saveSuccess, setSaveSuccess] = useState(false);

  async function loadConfig() {
    setLoading(true);
    setLoadError(null);
    try {
      const config = await getUrgencyScoringConfig();
      setForm(config);
    } catch (err) {
      setLoadError(extractApiError(err));
    } finally {
      setLoading(false);
    }
  }

  useEffect(() => {
    void loadConfig();
  }, []);

  async function handleSubmit(event: React.FormEvent) {
    event.preventDefault();
    setSubmitting(true);
    setSaveError(null);
    setSaveSuccess(false);
    try {
      const updated = await updateUrgencyScoringConfig(form);
      setForm(updated);
      setSaveSuccess(true);
    } catch (err) {
      setSaveError(extractApiError(err));
    } finally {
      setSubmitting(false);
    }
  }

  function updateField<K extends keyof FormState>(key: K, value: number) {
    setForm((prev) => ({ ...prev, [key]: value }));
  }

  return (
    <div className="mx-auto max-w-4xl space-y-6 px-4 py-8">
      <AppPageHeader
        title="Cấu hình chấm điểm nguy cấp"
        subtitle="Ngưỡng xếp hạng mức độ khẩn cấp. Trọng số tiêu chí được quản lý tại Tiêu chí nguy cấp."
      />

      <AppSectionCard
        title="Ngưỡng mức độ"
        description="Điểm cuối = điểm nền danh mục + các tiêu chí được chọn. Mức độ được xác định theo ngưỡng bên dưới."
      >
        {loading ? <p className="text-muted-foreground">Đang tải cấu hình…</p> : null}

        {!loading && loadError ? (
          <div className="space-y-3">
            <AppAlert severity="error">{loadError}</AppAlert>
            <AppButton variant="outlined" onClick={() => void loadConfig()}>
              Thử lại
            </AppButton>
          </div>
        ) : null}

        {!loading && !loadError ? (
          <form className="space-y-6" onSubmit={handleSubmit}>
            {saveError ? <AppAlert severity="error">{saveError}</AppAlert> : null}
            {saveSuccess ? <AppAlert severity="success">Đã lưu cấu hình.</AppAlert> : null}

            <div className="grid gap-4 sm:grid-cols-3">
              <AppTextField
                id="thresholdCritical"
                label="CRITICAL"
                type="number"
                slotProps={{ htmlInput: { min: 0, max: 100 } }}
                value={form.thresholdCritical}
                onChange={(event) =>
                  updateField('thresholdCritical', Number(event.target.value))
                }
                required
              />
              <AppTextField
                id="thresholdHigh"
                label="HIGH"
                type="number"
                slotProps={{ htmlInput: { min: 0, max: 100 } }}
                value={form.thresholdHigh}
                onChange={(event) =>
                  updateField('thresholdHigh', Number(event.target.value))
                }
                required
              />
              <AppTextField
                id="thresholdMedium"
                label="MEDIUM"
                type="number"
                slotProps={{ htmlInput: { min: 0, max: 100 } }}
                value={form.thresholdMedium}
                onChange={(event) =>
                  updateField('thresholdMedium', Number(event.target.value))
                }
                required
              />
            </div>
            <p className="text-xs text-muted-foreground">
              LOW: từ 0 điểm. Ngưỡng phải giảm dần: CRITICAL &gt; HIGH &gt; MEDIUM.
            </p>

            <AppButton type="submit" loading={submitting}>
              Lưu cấu hình
            </AppButton>
          </form>
        ) : null}
      </AppSectionCard>
    </div>
  );
}
