import { useEffect, useState, useRef } from 'react';
import { useNavigate } from 'react-router-dom';
import {
  Check,
  Copy,
  Loader2,
  Navigation,
  AlertCircle,
  Paperclip,
  X,
} from 'lucide-react';
import {
  submitCase,
  listPublicCategories,
  getUrgencyCriteria,
  type CitizenUrgencyCriterion,
  type PublicCaseStatus,
  type PublicCategory,
  type SubmitCaseRequest,
  type SubmitCaseResult,
} from '@/features/report-case/api/reportCaseApi';
import {
  fuzzyMatch,
  listProvinces,
  listWards,
  reverseGeocode,
  type ProvinceItem,
  type WardItem,
} from '@/features/report-case/api/locationApi';
import { ApiError } from '@/shared/api/types';
import { SectionLabel } from '@/shared/components/SectionLabel';
import { CaseCode } from '@/shared/components/CaseCode';

const DEFAULT_LAT = 10.762622;
const DEFAULT_LNG = 106.660172;
const MAX_EVIDENCE_FILE_BYTES = 100 * 1024 * 1024;
const EVIDENCE_OVERSIZE_HINT =
  'Đối với bằng chứng vượt 100MB, người dân vui lòng tải lên các dịch vụ lưu trữ khác (như Google Drive), sau đó gửi đường dẫn vào phần Mô tả (Description).';

type FormState = {
  selectedProvinceId: number | null;
  provinceCode: string;
  wardCode: string;
  addressText: string;
  latitude: number;
  longitude: number;
  incidentDate: string;
  incidentTime: string;
  categoryCode: string;
  description: string;
};

type TouchedFields = Partial<Record<keyof FormState, boolean>>;

function today(): string {
  return new Date().toISOString().split('T')[0];
}

type FormErrors = {
  provinceCode: string | null;
  wardCode: string | null;
  addressText: string | null;
  incidentDate: string | null;
  incidentTime: string | null;
  categoryCode: string | null;
  description: string | null;
};

function getErrors(f: FormState): FormErrors {
  const incidentDateTime =
    f.incidentDate && f.incidentTime ? new Date(`${f.incidentDate}T${f.incidentTime}:00`) : null;
  const isFuture = incidentDateTime !== null && incidentDateTime.getTime() > Date.now();
  return {
    provinceCode: !f.provinceCode ? 'Vui lòng chọn tỉnh/thành phố' : null,
    wardCode: !f.wardCode ? 'Vui lòng chọn phường/xã' : null,
    addressText: !f.addressText.trim() ? 'Vui lòng nhập địa chỉ cụ thể' : null,
    incidentDate: !f.incidentDate ? 'Vui lòng chọn ngày' : null,
    incidentTime: !f.incidentTime
      ? 'Vui lòng chọn giờ'
      : isFuture
        ? 'Thời gian xảy ra không được ở tương lai'
        : null,
    categoryCode: !f.categoryCode ? 'Vui lòng chọn tính chất vụ việc' : null,
    description: f.description.trim().length < 10 ? 'Mô tả phải có ít nhất 10 ký tự' : null,
  };
}

function statusLabel(s: PublicCaseStatus): string {
  switch (s) {
    case 'RECEIVED': return 'Đã tiếp nhận';
    case 'UNDER_REVIEW': return 'Đang xem xét';
    case 'IN_PROGRESS': return 'Đang xử lý';
    case 'COMPLETED': return 'Hoàn thành';
    case 'REJECTED': return 'Từ chối';
    default: return s;
  }
}

const SERVER_FIELD_MAP: Partial<Record<string, keyof FormErrors>> = {
  categoryCode: 'categoryCode',
  description: 'description',
  addressText: 'addressText',
  provinceCode: 'provinceCode',
  wardCode: 'wardCode',
  occurredAt: 'incidentDate',
  latitude: 'addressText',
  longitude: 'addressText',
};

function mapServerFieldErrors(
  items: Array<{ field?: string; code?: string; message?: string }>,
): { fieldErrors: Partial<FormErrors>; banner: string | null } {
  const fieldErrors: Partial<FormErrors> = {};
  let banner: string | null = null;

  for (const item of items) {
    if (item.field === 'profile' && item.code === 'incomplete') {
      banner =
        'Hồ sơ của bạn chưa đầy đủ. Vui lòng cập nhật họ tên và số điện thoại trước khi gửi báo cáo.';
      continue;
    }

    const mapped = item.field ? SERVER_FIELD_MAP[item.field] : undefined;
    if (!mapped) continue;

    const message =
      item.field === 'categoryCode' && item.code === 'unknown'
        ? 'Tính chất vụ việc không hợp lệ'
        : item.field === 'provinceCode' && item.code === 'unknown'
          ? 'Tỉnh/thành phố không hợp lệ'
          : item.field === 'wardCode' && item.code === 'unknown'
            ? 'Phường/xã không hợp lệ hoặc không thuộc tỉnh đã chọn'
            : item.message ?? 'Giá trị không hợp lệ';
    fieldErrors[mapped] = message;
  }

  return { fieldErrors, banner };
}

const selectClass =
  'w-full rounded border border-input bg-canvas px-3 py-3 text-sm focus:outline-none focus:ring-2 focus:ring-ring disabled:opacity-50';

const inputClass =
  'w-full rounded border border-input bg-canvas px-3 py-3 text-sm focus:outline-none focus:ring-2 focus:ring-ring';

function WizardDividerSection({
  children,
  sectionRef,
}: {
  children: React.ReactNode;
  sectionRef?: React.RefObject<HTMLDivElement | null>;
}) {
  return (
    <div ref={sectionRef} className="border-b border-row-divider px-5 py-5 last:border-b-0">
      {children}
    </div>
  );
}

export function ReportWizardPage() {
  const navigate = useNavigate();

  const [form, setForm] = useState<FormState>({
    selectedProvinceId: null,
    provinceCode: '',
    wardCode: '',
    addressText: '',
    latitude: DEFAULT_LAT,
    longitude: DEFAULT_LNG,
    incidentDate: today(),
    incidentTime: new Date().toTimeString().slice(0, 5),
    categoryCode: '',
    description: '',
  });

  const [urgencyCriteria, setUrgencyCriteria] = useState<CitizenUrgencyCriterion[]>([]);
  const [urgencyAnswers, setUrgencyAnswers] = useState<Record<string, boolean>>({});
  const [criteriaLoading, setCriteriaLoading] = useState(false);

  const [provinces, setProvinces] = useState<ProvinceItem[]>([]);
  const [wards, setWards] = useState<WardItem[]>([]);
  const [categories, setCategories] = useState<PublicCategory[]>([]);
  const [categoriesLoading, setCategoriesLoading] = useState(true);
  const [evidenceFiles, setEvidenceFiles] = useState<File[]>([]);
  const [evidenceFileError, setEvidenceFileError] = useState<string | null>(null);
  const [provincesLoading, setProvincesLoading] = useState(true);
  const [wardsLoading, setWardsLoading] = useState(false);
  const [locationLoadError, setLocationLoadError] = useState<string | null>(null);

  const [touched, setTouched] = useState<TouchedFields>({});
  const [geoLoading, setGeoLoading] = useState(false);
  const [submitting, setSubmitting] = useState(false);
  const [submitError, setSubmitError] = useState<string | null>(null);
  const [serverErrors, setServerErrors] = useState<Partial<FormErrors>>({});
  const [anonymityAcknowledged, setAnonymityAcknowledged] = useState(false);
  const [anonymityError, setAnonymityError] = useState<string | null>(null);
  const [submitResult, setSubmitResult] = useState<SubmitCaseResult | null>(null);
  const [copied, setCopied] = useState(false);

  const sectionRefs = {
    location: useRef<HTMLDivElement>(null),
    addressText: useRef<HTMLDivElement>(null),
    incidentDate: useRef<HTMLDivElement>(null),
    categoryCode: useRef<HTMLDivElement>(null),
    description: useRef<HTMLDivElement>(null),
  };

  const errors = getErrors(form);
  const hasErrors = Object.values(errors).some(Boolean);

  const selectedProvinceName = provinces.find((p) => p.code === form.provinceCode)?.name;
  const selectedWardName = wards.find((w) => w.code === form.wardCode)?.name;
  const selectedCategoryName = categories.find((c) => c.code === form.categoryCode)?.name;

  useEffect(() => {
    let cancelled = false;
    setCategoriesLoading(true);
    listPublicCategories()
      .then((data) => {
        if (!cancelled) setCategories(data);
      })
      .catch(() => {
        if (!cancelled) setCategories([]);
      })
      .finally(() => {
        if (!cancelled) setCategoriesLoading(false);
      });
    return () => {
      cancelled = true;
    };
  }, []);

  useEffect(() => {
    let cancelled = false;
    setProvincesLoading(true);
    setLocationLoadError(null);
    listProvinces()
      .then((data) => {
        if (!cancelled) setProvinces(data);
      })
      .catch(() => {
        if (!cancelled) {
          setLocationLoadError('Không thể tải danh sách tỉnh/thành phố. Vui lòng thử lại sau.');
        }
      })
      .finally(() => {
        if (!cancelled) setProvincesLoading(false);
      });
    return () => {
      cancelled = true;
    };
  }, []);

  useEffect(() => {
    if (form.selectedProvinceId == null) {
      setWards([]);
      return;
    }

    let cancelled = false;
    setWardsLoading(true);
    listWards(form.selectedProvinceId)
      .then((data) => {
        if (!cancelled) setWards(data);
      })
      .catch(() => {
        if (!cancelled) setWards([]);
      })
      .finally(() => {
        if (!cancelled) setWardsLoading(false);
      });

    return () => {
      cancelled = true;
    };
  }, [form.selectedProvinceId]);

  useEffect(() => {
    if (!form.categoryCode) {
      setUrgencyCriteria([]);
      setUrgencyAnswers({});
      return;
    }

    let cancelled = false;
    setCriteriaLoading(true);
    getUrgencyCriteria(form.categoryCode)
      .then((data) => {
        if (!cancelled) {
          setUrgencyCriteria(data);
          setUrgencyAnswers({});
        }
      })
      .catch(() => {
        if (!cancelled) {
          setUrgencyCriteria([]);
          setUrgencyAnswers({});
        }
      })
      .finally(() => {
        if (!cancelled) setCriteriaLoading(false);
      });

    return () => {
      cancelled = true;
    };
  }, [form.categoryCode]);

  function touch(field: keyof TouchedFields) {
    setTouched((t) => ({ ...t, [field]: true }));
  }

  function fieldError(field: keyof FormErrors): string | null {
    if (serverErrors[field]) return serverErrors[field]!;
    return touched[field] ? errors[field] : null;
  }

  function handleProvinceChange(provinceId: number | null) {
    if (provinceId == null) {
      setForm((f) => ({
        ...f,
        selectedProvinceId: null,
        provinceCode: '',
        wardCode: '',
      }));
      return;
    }

    const province = provinces.find((p) => p.id === provinceId);
    setForm((f) => ({
      ...f,
      selectedProvinceId: provinceId,
      provinceCode: province?.code ?? String(provinceId),
      wardCode: '',
    }));
    touch('provinceCode');
  }

  function handleWardChange(wardCode: string) {
    setForm((f) => ({ ...f, wardCode }));
    touch('wardCode');
  }

  async function handleGeo() {
    if (!navigator.geolocation) return;
    setGeoLoading(true);
    setSubmitError(null);

    navigator.geolocation.getCurrentPosition(
      async (pos) => {
        const { latitude, longitude } = pos.coords;
        setForm((f) => ({ ...f, latitude, longitude }));

        try {
          const geo = await reverseGeocode(latitude, longitude);
          const province = fuzzyMatch(provinces, geo.provinceName);
          if (!province) {
            setSubmitError('Không thể khớp tỉnh/thành phố từ GPS. Vui lòng chọn thủ công.');
            setGeoLoading(false);
            return;
          }

          handleProvinceChange(province.id);
          const wardList = await listWards(province.id);
          setWards(wardList);

          const ward = fuzzyMatch(wardList, geo.wardName);
          if (ward) {
            setForm((f) => ({
              ...f,
              selectedProvinceId: province.id,
              provinceCode: province.code,
              wardCode: ward.code,
            }));
          }
        } catch {
          setSubmitError('Không thể xác định tỉnh/phường từ GPS. Vui lòng chọn thủ công.');
        } finally {
          setGeoLoading(false);
        }
      },
      () => {
        setGeoLoading(false);
      },
      { timeout: 8000 },
    );
  }

  async function handleSubmit() {
    setTouched({
      provinceCode: true,
      wardCode: true,
      addressText: true,
      incidentDate: true,
      incidentTime: true,
      categoryCode: true,
      description: true,
    });

    if (hasErrors) {
      const firstErrorKey = (
        ['provinceCode', 'wardCode', 'addressText', 'incidentDate', 'incidentTime', 'categoryCode', 'description'] as const
      ).find((k) => errors[k]);
      if (firstErrorKey) {
        const scrollKey =
          firstErrorKey === 'incidentTime'
            ? 'incidentDate'
            : firstErrorKey === 'provinceCode' || firstErrorKey === 'wardCode'
              ? 'location'
              : firstErrorKey;
        sectionRefs[scrollKey]?.current?.scrollIntoView({ behavior: 'smooth', block: 'start' });
      }
      return;
    }

    if (!anonymityAcknowledged) {
      setAnonymityError('Vui lòng xác nhận bạn đã đọc và đồng ý với cam kết bảo mật danh tính.');
      return;
    }
    setAnonymityError(null);

    setSubmitting(true);
    setSubmitError(null);
    setServerErrors({});

    try {
      const occurredAt = new Date(`${form.incidentDate}T${form.incidentTime}:00`).toISOString();

      const body: SubmitCaseRequest = {
        categoryCode: form.categoryCode,
        description: form.description.trim(),
        occurredAt,
        latitude: form.latitude,
        longitude: form.longitude,
        provinceCode: form.provinceCode,
        wardCode: form.wardCode,
        addressText: form.addressText.trim() || undefined,
        urgencyAnswers,
        evidenceFiles: evidenceFiles.map((f) => ({
          fileName: f.name,
          mimeType: f.type || 'application/octet-stream',
          fileSize: f.size,
        })),
        anonymityAcknowledged: true,
      };

      const result = await submitCase(body);
      if (evidenceFiles.length > 0 && result.evidenceUploadUrls.length > 0) {
        navigate(`/report/${encodeURIComponent(result.caseCode)}/upload`, {
          state: {
            caseCode: result.caseCode,
            files: evidenceFiles,
            evidenceUploadUrls: result.evidenceUploadUrls,
          },
        });
        return;
      }
      setSubmitResult(result);
    } catch (err) {
      if (err instanceof ApiError) {
        if (err.status === 400) {
          const { fieldErrors, banner } = mapServerFieldErrors(err.problem.errors ?? []);
          if (Object.keys(fieldErrors).length > 0) {
            setServerErrors(fieldErrors);
            setTouched((t) => ({
              ...t,
              ...Object.fromEntries(
                Object.keys(fieldErrors).map((key) => [key, true]),
              ),
            }));
            const firstErrorKey = (
              ['provinceCode', 'wardCode', 'addressText', 'incidentDate', 'incidentTime', 'categoryCode', 'description'] as const
            ).find((k) => fieldErrors[k]);
            if (firstErrorKey) {
              const scrollKey =
                firstErrorKey === 'incidentTime'
                  ? 'incidentDate'
                  : firstErrorKey === 'provinceCode' || firstErrorKey === 'wardCode'
                    ? 'location'
                    : firstErrorKey;
              sectionRefs[scrollKey]?.current?.scrollIntoView({ behavior: 'smooth', block: 'start' });
            }
          }
          setSubmitError(
            banner ?? err.problem.detail ?? 'Dữ liệu không hợp lệ. Vui lòng kiểm tra lại.',
          );
        } else if (err.status === 401) {
          setSubmitError('Phiên đăng nhập đã hết hạn. Vui lòng đăng nhập lại.');
        } else if (err.status === 403) {
          setSubmitError('Bạn không có quyền thực hiện thao tác này.');
        } else {
          setSubmitError('Đã có lỗi xảy ra. Vui lòng thử lại sau.');
        }
      } else {
        setSubmitError('Không thể kết nối máy chủ. Vui lòng kiểm tra kết nối mạng.');
      }
    } finally {
      setSubmitting(false);
    }
  }

  function handleCopy() {
    if (!submitResult?.caseCode) return;
    void navigator.clipboard.writeText(submitResult.caseCode);
    setCopied(true);
    setTimeout(() => setCopied(false), 2000);
  }

  function handleFileAdd(e: React.ChangeEvent<HTMLInputElement>) {
    const picked = e.target.files;
    if (!picked?.length) return;
    const accepted: File[] = [];
    let rejectedOversize = false;
    for (const file of Array.from(picked)) {
      if (file.size > MAX_EVIDENCE_FILE_BYTES) {
        rejectedOversize = true;
      } else {
        accepted.push(file);
      }
    }
    if (rejectedOversize) {
      setEvidenceFileError(EVIDENCE_OVERSIZE_HINT);
    } else {
      setEvidenceFileError(null);
    }
    if (accepted.length > 0) {
      setEvidenceFiles((prev) => [...prev, ...accepted]);
    }
    e.target.value = '';
  }

  function handleRemoveFile(index: number) {
    setEvidenceFiles((prev) => prev.filter((_, i) => i !== index));
    setEvidenceFileError(null);
  }

  if (submitResult) {
    return (
      <div className="mx-auto w-full max-w-lg px-6 py-8 space-y-5">
        <div className="rounded-lg border border-green-200 bg-green-50 p-6 text-center">
          <div className="mx-auto mb-3 flex h-14 w-14 items-center justify-center rounded-full bg-success">
            <Check className="h-7 w-7 text-white" />
          </div>
          <h2 className="text-xl font-semibold text-success mb-1">Báo cáo đã được tiếp nhận</h2>
          <p className="text-sm text-muted-foreground">
            {submitResult.message || 'Vụ việc của bạn đã được ghi nhận thành công.'}
          </p>
        </div>

        <div className="rounded-lg border border-border bg-card p-5 space-y-3">
          <div className="flex items-center justify-between text-sm">
            <span className="text-muted-foreground">Trạng thái</span>
            <span className="font-medium text-primary">
              {statusLabel(submitResult.publicStatus)}
            </span>
          </div>
          <div>
            <p className="mb-2 text-center text-xs text-muted-foreground">Mã báo cáo của bạn</p>
            <div className="flex items-center justify-center gap-3">
              <CaseCode className="text-2xl font-bold tracking-widest text-primary">
                {submitResult.caseCode}
              </CaseCode>
              <button
                type="button"
                onClick={handleCopy}
                className="rounded p-2 transition-colors hover:bg-canvas"
                aria-label="Sao chép mã"
              >
                {copied ? (
                  <Check className="h-4 w-4 text-success" />
                ) : (
                  <Copy className="h-4 w-4 text-muted-foreground" />
                )}
              </button>
            </div>
            <p className="mt-2 text-center text-xs text-muted-foreground">
              Lưu mã này để tra cứu tình trạng báo cáo
            </p>
          </div>
        </div>

        <button
          type="button"
          onClick={() => navigate('/my-reports')}
          className="h-[42px] w-full rounded-md bg-primary text-sm font-medium text-primary-foreground transition-colors hover:bg-primary/90"
        >
          Xem báo cáo của tôi
        </button>
        <button
          type="button"
          onClick={() => navigate('/')}
          className="w-full py-1 text-center text-sm text-muted-foreground hover:text-foreground"
        >
          Về trang chủ
        </button>
      </div>
    );
  }

  return (
    <div className="mx-auto w-full max-w-xl px-6 py-6 pb-24">
      <h1 className="mb-5 text-lg font-semibold text-primary">Gửi báo cáo tội phạm</h1>

      <div className="overflow-hidden rounded-lg border border-border bg-card">
        {/* Location */}
        <WizardDividerSection sectionRef={sectionRefs.location}>
          <SectionLabel>Địa điểm xảy ra</SectionLabel>

          {locationLoadError && (
            <p className="mb-2 text-xs text-destructive">{locationLoadError}</p>
          )}

          <div className="space-y-3">
            <div className="space-y-2">
              <label className="block text-xs font-medium text-muted-foreground">
                Tỉnh/Thành phố <span className="text-destructive">*</span>
              </label>
              <select
                value={form.selectedProvinceId ?? ''}
                onChange={(e) => {
                  const value = e.target.value;
                  handleProvinceChange(value ? Number(value) : null);
                }}
                disabled={provincesLoading}
                className={`${selectClass} ${fieldError('provinceCode') ? 'border-destructive' : ''}`}
              >
                <option value="">— Chọn tỉnh/thành phố —</option>
                {provinces.map((province) => (
                  <option key={province.id} value={province.id}>
                    {province.name}
                  </option>
                ))}
              </select>
              {fieldError('provinceCode') && (
                <p className="text-xs text-destructive">{fieldError('provinceCode')}</p>
              )}
            </div>

            <div className="space-y-2">
              <label className="block text-xs font-medium text-muted-foreground">
                Phường/Xã <span className="text-destructive">*</span>
              </label>
              <select
                value={form.wardCode}
                onChange={(e) => handleWardChange(e.target.value)}
                disabled={form.selectedProvinceId == null || wardsLoading}
                className={`${selectClass} ${fieldError('wardCode') ? 'border-destructive' : ''}`}
              >
                <option value="">
                  {wardsLoading ? 'Đang tải...' : '— Chọn phường/xã —'}
                </option>
                {wards.map((ward) => (
                  <option key={ward.id} value={ward.code}>
                    {ward.name}
                  </option>
                ))}
              </select>
              {fieldError('wardCode') && (
                <p className="text-xs text-destructive">{fieldError('wardCode')}</p>
              )}
            </div>

            <button
              type="button"
              onClick={handleGeo}
              disabled={geoLoading || provincesLoading}
              className="flex items-center gap-2 text-sm text-primary hover:underline disabled:opacity-50"
            >
              {geoLoading ? (
                <Loader2 className="h-4 w-4 animate-spin" />
              ) : (
                <Navigation className="h-4 w-4" />
              )}
              {geoLoading ? 'Đang xác định vị trí...' : 'Dùng vị trí hiện tại (GPS)'}
            </button>

            <div
              className={`rounded-lg border-2 bg-canvas p-4 space-y-2 ${
                fieldError('addressText')
                  ? 'border-destructive/50'
                  : 'border-dashed border-primary/25'
              }`}
            >
              <label
                htmlFor="report-address-text"
                className="block text-sm font-medium text-primary"
              >
                Địa chỉ cụ thể <span className="text-destructive">*</span>
              </label>
              <p className="text-xs text-muted-foreground">
                Số nhà, tên đường, hẻm/ngõ hoặc mốc gần hiện trường
              </p>
              <input
                id="report-address-text"
                type="text"
                value={form.addressText}
                onChange={(e) => setForm((f) => ({ ...f, addressText: e.target.value }))}
                onBlur={() => touch('addressText')}
                placeholder="Ví dụ: 235 Nguyễn Trãi, hẻm 189"
                className={`${inputClass} bg-card ${
                  fieldError('addressText') ? 'border-destructive' : ''
                }`}
              />
              {fieldError('addressText') && (
                <p className="text-xs text-destructive">{fieldError('addressText')}</p>
              )}
            </div>
          </div>
        </WizardDividerSection>

        {/* Time */}
        <WizardDividerSection sectionRef={sectionRefs.incidentDate}>
          <SectionLabel>
            Thời gian xảy ra <span className="text-destructive">*</span>
          </SectionLabel>
          <div className="grid grid-cols-2 gap-3">
            <div>
              <label className="mb-1 block text-xs font-medium text-muted-foreground">Ngày</label>
              <input
                type="date"
                value={form.incidentDate}
                max={today()}
                onChange={(e) => {
                  setForm((f) => ({ ...f, incidentDate: e.target.value }));
                  setServerErrors((s) => ({ ...s, incidentDate: undefined }));
                }}
                onBlur={() => touch('incidentDate')}
                className={`${inputClass} py-2.5 ${
                  fieldError('incidentDate') ? 'border-destructive' : ''
                }`}
              />
              {fieldError('incidentDate') ? (
                <p className="mt-1 text-xs text-destructive">{fieldError('incidentDate')}</p>
              ) : (
                <p className="mt-1 text-xs text-muted-foreground">Định dạng: DD/MM/YYYY</p>
              )}
            </div>
            <div>
              <label className="mb-1 block text-xs font-medium text-muted-foreground">Giờ (24h)</label>
              <input
                type="time"
                value={form.incidentTime}
                onChange={(e) => {
                  setForm((f) => ({ ...f, incidentTime: e.target.value }));
                  setServerErrors((s) => ({ ...s, incidentTime: undefined }));
                }}
                onBlur={() => touch('incidentTime')}
                className={`${inputClass} py-2.5 ${
                  fieldError('incidentTime') ? 'border-destructive' : ''
                }`}
              />
              {fieldError('incidentTime') ? (
                <p className="mt-1 text-xs text-destructive">{fieldError('incidentTime')}</p>
              ) : (
                <p className="mt-1 text-xs text-muted-foreground">Định dạng: HH:MM</p>
              )}
            </div>
          </div>
        </WizardDividerSection>

        {/* Content: category + description */}
        <WizardDividerSection sectionRef={sectionRefs.categoryCode}>
          <SectionLabel>
            Tính chất vụ việc <span className="text-destructive">*</span>
          </SectionLabel>
          <select
            value={form.categoryCode}
            onChange={(e) => setForm((f) => ({ ...f, categoryCode: e.target.value }))}
            onBlur={() => touch('categoryCode')}
            disabled={categoriesLoading}
            className={`${selectClass} ${
              fieldError('categoryCode') ? 'border-destructive' : ''
            }`}
          >
            <option value="">— Chọn tính chất vụ việc —</option>
            {categories.map((cat) => (
              <option key={cat.code} value={cat.code}>
                {cat.name}
              </option>
            ))}
          </select>
          {fieldError('categoryCode') && (
            <p className="mt-1 text-xs text-destructive">{fieldError('categoryCode')}</p>
          )}
        </WizardDividerSection>

        {form.categoryCode && (
          <WizardDividerSection>
            <SectionLabel>Mức độ khẩn cấp</SectionLabel>
            <p className="mb-3 text-xs text-muted-foreground">
              Chọn các yếu tố áp dụng để hệ thống đánh giá mức độ ưu tiên.
            </p>
            {criteriaLoading && (
              <p className="text-sm text-muted-foreground">Đang tải câu hỏi…</p>
            )}
            {!criteriaLoading && urgencyCriteria.length === 0 && (
              <p className="text-sm text-muted-foreground">
                Không có tiêu chí bổ sung cho loại vụ việc này.
              </p>
            )}
            {!criteriaLoading && urgencyCriteria.length > 0 && (
              <div className="space-y-2.5">
                {urgencyCriteria.map((criterion) => (
                  <label key={criterion.code} className="flex cursor-pointer items-center gap-3">
                    <input
                      type="checkbox"
                      checked={Boolean(urgencyAnswers[criterion.code])}
                      onChange={(e) =>
                        setUrgencyAnswers((prev) => ({
                          ...prev,
                          [criterion.code]: e.target.checked,
                        }))
                      }
                      className="h-4 w-4 rounded border-input accent-primary"
                    />
                    <span className="text-sm text-foreground/80">{criterion.questionText}</span>
                  </label>
                ))}
              </div>
            )}
          </WizardDividerSection>
        )}

        <WizardDividerSection sectionRef={sectionRefs.description}>
          <SectionLabel>
            Mô tả <span className="text-destructive">*</span>
          </SectionLabel>
          <textarea
            value={form.description}
            onChange={(e) => setForm((f) => ({ ...f, description: e.target.value }))}
            onBlur={() => touch('description')}
            rows={5}
            placeholder="Mô tả cụ thể những gì đã xảy ra, đặc điểm đối tượng, thiệt hại (nếu có)..."
            className={`w-full resize-none ${inputClass} ${
              fieldError('description') ? 'border-destructive' : ''
            }`}
          />
          <div className="mt-1 flex justify-between">
            {fieldError('description') ? (
              <p className="text-xs text-destructive">{fieldError('description')}</p>
            ) : (
              <p className="text-xs text-muted-foreground">Tối thiểu 10 ký tự</p>
            )}
            <p className="text-xs text-muted-foreground">{form.description.length} ký tự</p>
          </div>
        </WizardDividerSection>

        {/* Evidence */}
        <WizardDividerSection>
          <SectionLabel optional="(tùy chọn)">Bằng chứng</SectionLabel>
          <p className="mb-3 text-xs text-muted-foreground">{EVIDENCE_OVERSIZE_HINT}</p>
          <label className="flex cursor-pointer flex-col items-center justify-center rounded-lg border-2 border-dashed border-input bg-canvas px-4 py-6 text-center hover:border-primary/40">
            <Paperclip className="mb-2 h-6 w-6 text-muted-foreground" />
            <span className="text-sm text-muted-foreground">
              Chọn ảnh hoặc video đính kèm (tối đa 100MB/tệp)
            </span>
            <input
              type="file"
              multiple
              accept="image/*,video/*"
              className="hidden"
              onChange={handleFileAdd}
            />
          </label>
          {evidenceFiles.length > 0 && (
            <ul className="mt-3 space-y-2">
              {evidenceFiles.map((file, index) => (
                <li
                  key={`${file.name}-${index}`}
                  className="flex items-center gap-2 rounded border border-border bg-card px-3 py-2 text-sm"
                >
                  <Paperclip className="h-4 w-4 shrink-0 text-muted-foreground" />
                  <span className="flex-1 truncate text-foreground/80">{file.name}</span>
                  <button
                    type="button"
                    onClick={() => handleRemoveFile(index)}
                    className="rounded p-1 text-muted-foreground hover:text-destructive"
                    aria-label="Xóa tệp"
                  >
                    <X className="h-4 w-4" />
                  </button>
                </li>
              ))}
            </ul>
          )}
          {evidenceFileError && (
            <p className="mt-2 text-xs text-warning">{evidenceFileError}</p>
          )}
        </WizardDividerSection>

        {/* Review summary */}
        <WizardDividerSection>
          <SectionLabel>Xem lại thông tin</SectionLabel>
          <dl className="space-y-2 text-sm">
            <div className="flex gap-2">
              <dt className="w-24 shrink-0 text-muted-foreground">Địa điểm</dt>
              <dd className="text-foreground/80">
                {[form.addressText, selectedWardName, selectedProvinceName].filter(Boolean).join(', ') || '—'}
              </dd>
            </div>
            <div className="flex gap-2">
              <dt className="w-24 shrink-0 text-muted-foreground">Thời gian</dt>
              <dd className="text-foreground/80">
                {form.incidentDate && form.incidentTime
                  ? `${form.incidentDate.split('-').reverse().join('/')} ${form.incidentTime}`
                  : '—'}
              </dd>
            </div>
            <div className="flex gap-2">
              <dt className="w-24 shrink-0 text-muted-foreground">Loại</dt>
              <dd className="text-foreground/80">{selectedCategoryName || '—'}</dd>
            </div>
            <div className="flex gap-2">
              <dt className="w-24 shrink-0 text-muted-foreground">Mô tả</dt>
              <dd className="line-clamp-2 text-foreground/80">{form.description.trim() || '—'}</dd>
            </div>
            {evidenceFiles.length > 0 && (
              <div className="flex gap-2">
                <dt className="w-24 shrink-0 text-muted-foreground">Bằng chứng</dt>
                <dd className="text-foreground/80">{evidenceFiles.length} tệp</dd>
              </div>
            )}
          </dl>

          <div className="mt-4 rounded-md border border-border bg-canvas/60 p-4">
            <p className="text-sm leading-relaxed text-foreground/90">
              Thông tin danh tính của bạn được mã hóa và bảo vệ. Cán bộ xử lý vụ việc chỉ thấy nội dung
              báo cáo, địa điểm và bằng chứng — không mặc định hiển thị họ tên hay số điện thoại của
              người tố giác.
            </p>
            <label className="mt-3 flex cursor-pointer items-start gap-2 text-sm">
              <input
                type="checkbox"
                checked={anonymityAcknowledged}
                onChange={(e) => {
                  setAnonymityAcknowledged(e.target.checked);
                  if (e.target.checked) setAnonymityError(null);
                }}
                className="mt-0.5 h-4 w-4 rounded border-border"
              />
              <span>
                Tôi đã đọc và hiểu cách hệ thống bảo vệ danh tính người tố giác khi gửi báo cáo này.
              </span>
            </label>
            {anonymityError && (
              <p className="mt-2 text-xs text-destructive">{anonymityError}</p>
            )}
          </div>
        </WizardDividerSection>
      </div>

      {submitError && (
        <div className="mt-4 flex items-start gap-2 rounded-md border border-destructive/20 bg-destructive/5 px-3 py-3 text-sm text-destructive">
          <AlertCircle className="h-4 w-4 shrink-0 mt-0.5" />
          <span>{submitError}</span>
        </div>
      )}

      <div className="mt-5 space-y-2">
        <button
          type="button"
          onClick={handleSubmit}
          disabled={submitting}
          className="flex h-[42px] w-full items-center justify-center gap-2 rounded-md bg-primary text-sm font-medium text-primary-foreground transition-colors hover:bg-primary/90 disabled:opacity-60"
        >
          {submitting ? (
            <>
              <Loader2 className="h-4 w-4 animate-spin" />
              Đang gửi báo cáo...
            </>
          ) : (
            'Gửi báo cáo'
          )}
        </button>

        <button
          type="button"
          onClick={() => navigate('/')}
          className="w-full py-1 text-center text-sm text-muted-foreground hover:text-foreground"
        >
          Hủy
        </button>
      </div>
    </div>
  );
}
