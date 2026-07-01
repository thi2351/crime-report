import { useEffect, useState } from 'react';

import {
  getUrgencyScoringConfig,
  updateUrgencyScoringConfig,
  type UrgencyScoringConfig,
} from '@/features/admin/api/adminUrgencyScoringApi';
import { ApiError } from '@/shared/api/types';
import { Alert, AlertDescription } from '@/components/ui/alert';
import { Button } from '@/components/ui/button';
import {
  Card,
  CardContent,
  CardDescription,
  CardHeader,
  CardTitle,
} from '@/components/ui/card';
import { Input } from '@/components/ui/input';
import { Label } from '@/components/ui/label';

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
    <div className="mx-auto max-w-3xl space-y-6 px-4 py-8">
      <div>
        <h1 className="text-2xl font-semibold text-primary">
          Cấu hình chấm điểm nguy cấp
        </h1>
        <p className="mt-1 text-muted-foreground">
          Ngưỡng xếp hạng mức độ khẩn cấp. Trọng số tiêu chí được quản lý tại{' '}
          <a href="/admin/urgency-criteria" className="text-primary underline">
            Tiêu chí nguy cấp
          </a>
          .
        </p>
      </div>

      <Card>
        <CardHeader>
          <CardTitle className="text-xl">Ngưỡng mức độ</CardTitle>
          <CardDescription>
            Điểm cuối = điểm nền danh mục + các tiêu chí được chọn. Mức độ được
            xác định theo ngưỡng bên dưới.
          </CardDescription>
        </CardHeader>
        <CardContent>
          {loading && (
            <p className="text-muted-foreground">Đang tải cấu hình…</p>
          )}

          {!loading && loadError && (
            <div className="space-y-3">
              <Alert variant="destructive">
                <AlertDescription>{loadError}</AlertDescription>
              </Alert>
              <Button variant="outline" onClick={() => void loadConfig()}>
                Thử lại
              </Button>
            </div>
          )}

          {!loading && !loadError && (
            <form className="space-y-6" onSubmit={handleSubmit}>
              {saveError && (
                <Alert variant="destructive">
                  <AlertDescription>{saveError}</AlertDescription>
                </Alert>
              )}
              {saveSuccess && (
                <Alert>
                  <AlertDescription>Đã lưu cấu hình.</AlertDescription>
                </Alert>
              )}

              <div className="grid gap-4 sm:grid-cols-3">
                <div className="space-y-2">
                  <Label htmlFor="thresholdCritical">CRITICAL</Label>
                  <Input
                    id="thresholdCritical"
                    type="number"
                    min={0}
                    max={100}
                    value={form.thresholdCritical}
                    onChange={(e) =>
                      updateField('thresholdCritical', Number(e.target.value))
                    }
                    required
                  />
                </div>
                <div className="space-y-2">
                  <Label htmlFor="thresholdHigh">HIGH</Label>
                  <Input
                    id="thresholdHigh"
                    type="number"
                    min={0}
                    max={100}
                    value={form.thresholdHigh}
                    onChange={(e) =>
                      updateField('thresholdHigh', Number(e.target.value))
                    }
                    required
                  />
                </div>
                <div className="space-y-2">
                  <Label htmlFor="thresholdMedium">MEDIUM</Label>
                  <Input
                    id="thresholdMedium"
                    type="number"
                    min={0}
                    max={100}
                    value={form.thresholdMedium}
                    onChange={(e) =>
                      updateField('thresholdMedium', Number(e.target.value))
                    }
                    required
                  />
                </div>
              </div>
              <p className="text-xs text-muted-foreground">
                LOW: từ 0 điểm. Ngưỡng phải giảm dần: CRITICAL &gt; HIGH &gt;
                MEDIUM.
              </p>

              <Button type="submit" disabled={submitting}>
                {submitting ? 'Đang lưu…' : 'Lưu cấu hình'}
              </Button>
            </form>
          )}
        </CardContent>
      </Card>
    </div>
  );
}
