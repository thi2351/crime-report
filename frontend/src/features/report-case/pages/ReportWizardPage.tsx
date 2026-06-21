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
  hasWeapon: boolean;
  isHappeningNow: boolean;
  hasInjuredPeople: boolean;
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
  return {
    provinceCode: !f.provinceCode ? 'Vui lòng chọn tỉnh/thành phố' : null,
    wardCode: !f.wardCode ? 'Vui lòng chọn phường/xã' : null,
    addressText: !f.addressText.trim() ? 'Vui lòng nhập địa chỉ cụ thể' : null,
    incidentDate: !f.incidentDate ? 'Vui lòng chọn ngày' : null,
    incidentTime: !f.incidentTime ? 'Vui lòng chọn giờ' : null,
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

function filterBySearch<T extends { name: string }>(items: T[], query: string): T[] {
  const q = query.trim().toLowerCase();
  if (!q) return items;
  return items.filter((item) => item.name.toLowerCase().includes(q));
}

const selectClass =
  'w-full rounded border border-[#D8DEE6] bg-[#f8fafc] px-3 py-3 text-sm focus:outline-none focus:ring-2 focus:ring-[#1E3A5F] disabled:opacity-50';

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
    hasWeapon: false,
    isHappeningNow: false,
    hasInjuredPeople: false,
  });

  const [provinces, setProvinces] = useState<ProvinceItem[]>([]);
  const [wards, setWards] = useState<WardItem[]>([]);
  const [categories, setCategories] = useState<PublicCategory[]>([]);
  const [categoriesLoading, setCategoriesLoading] = useState(true);
  const [evidenceFiles, setEvidenceFiles] = useState<File[]>([]);
  const [evidenceFileError, setEvidenceFileError] = useState<string | null>(null);
  const [provinceSearch, setProvinceSearch] = useState('');
  const [wardSearch, setWardSearch] = useState('');
  const [provincesLoading, setProvincesLoading] = useState(true);
  const [wardsLoading, setWardsLoading] = useState(false);
  const [locationLoadError, setLocationLoadError] = useState<string | null>(null);

  const [touched, setTouched] = useState<TouchedFields>({});
  const [geoLoading, setGeoLoading] = useState(false);
  const [submitting, setSubmitting] = useState(false);
  const [submitError, setSubmitError] = useState<string | null>(null);
  const [serverErrors, setServerErrors] = useState<Partial<FormErrors>>({});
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
  const filteredProvinces = filterBySearch(provinces, provinceSearch);
  const filteredWards = filterBySearch(wards, wardSearch);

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
      setWardSearch('');
      return;
    }

    const province = provinces.find((p) => p.id === provinceId);
    setForm((f) => ({
      ...f,
      selectedProvinceId: provinceId,
      provinceCode: province?.code ?? String(provinceId),
      wardCode: '',
    }));
    setWardSearch('');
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
        urgencyAnswers: {
          hasWeapon: form.hasWeapon,
          isHappeningNow: form.isHappeningNow,
          hasInjuredPeople: form.hasInjuredPeople,
        },
        evidenceFiles: evidenceFiles.map((f) => ({
          fileName: f.name,
          mimeType: f.type || 'application/octet-stream',
          fileSize: f.size,
        })),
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
      <div className="mx-auto w-full max-w-lg px-4 py-6 space-y-5">
        <div className="rounded-lg border border-green-200 bg-green-50 p-6 text-center">
          <div className="mx-auto mb-3 flex h-14 w-14 items-center justify-center rounded-full bg-[#1B6B3A]">
            <Check className="h-7 w-7 text-white" />
          </div>
          <h2 className="text-xl font-semibold text-[#1B6B3A] mb-1">Báo cáo đã được tiếp nhận</h2>
          <p className="text-sm text-gray-600">
            {submitResult.message || 'Vụ việc của bạn đã được ghi nhận thành công.'}
          </p>
        </div>

        <div className="rounded-lg border border-[#D8DEE6] bg-white p-5 space-y-3">
          <div className="flex items-center justify-between text-sm">
            <span className="text-gray-500">Trạng thái</span>
            <span className="font-medium text-[#1E3A5F]">
              {statusLabel(submitResult.publicStatus)}
            </span>
          </div>
          <div>
            <p className="mb-2 text-center text-xs text-gray-500">Mã báo cáo của bạn</p>
            <div className="flex items-center justify-center gap-3">
              <span className="font-mono text-2xl font-bold tracking-widest text-[#1E3A5F]">
                {submitResult.caseCode}
              </span>
              <button
                type="button"
                onClick={handleCopy}
                className="rounded p-2 transition-colors hover:bg-[#F4F6F9]"
                aria-label="Sao chép mã"
              >
                {copied ? (
                  <Check className="h-4 w-4 text-[#1B6B3A]" />
                ) : (
                  <Copy className="h-4 w-4 text-gray-400" />
                )}
              </button>
            </div>
            <p className="mt-2 text-center text-xs text-gray-400">
              Lưu mã này để tra cứu tình trạng báo cáo
            </p>
          </div>
        </div>

        <button
          type="button"
          onClick={() => navigate('/my-reports')}
          className="h-12 w-full rounded-md bg-[#1E3A5F] text-sm font-medium text-white transition-colors hover:bg-[#16304f]"
        >
          Xem báo cáo của tôi
        </button>
        <button
          type="button"
          onClick={() => navigate('/')}
          className="w-full py-1 text-center text-sm text-gray-400 hover:text-gray-600"
        >
          Về trang chủ
        </button>
      </div>
    );
  }

  return (
    <div className="mx-auto w-full max-w-lg px-4 py-6 space-y-5">
      <div className="flex items-center justify-between">
        <h1 className="text-xl font-semibold text-[#1E3A5F]">Gửi báo cáo tội phạm</h1>
      </div>

      {/* Section: Địa điểm */}
      <section ref={sectionRefs.location} className="rounded-lg border border-[#D8DEE6] bg-white p-5 space-y-4">
        <h2 className="text-base font-semibold text-[#1E3A5F]">Địa điểm xảy ra</h2>

        {locationLoadError && (
          <p className="text-xs text-red-500">{locationLoadError}</p>
        )}

        <div className="space-y-2">
          <label className="block text-xs font-medium text-gray-600">
            Tỉnh/Thành phố <span className="text-red-500">*</span>
          </label>
          <input
            type="search"
            value={provinceSearch}
            onChange={(e) => setProvinceSearch(e.target.value)}
            placeholder="Tìm tỉnh/thành phố..."
            disabled={provincesLoading}
            className="w-full rounded border border-[#D8DEE6] bg-white px-3 py-2 text-sm focus:outline-none focus:ring-2 focus:ring-[#1E3A5F]"
          />
          <select
            value={form.selectedProvinceId ?? ''}
            onChange={(e) => {
              const value = e.target.value;
              handleProvinceChange(value ? Number(value) : null);
            }}
            disabled={provincesLoading}
            className={`${selectClass} ${fieldError('provinceCode') ? 'border-red-400' : ''}`}
          >
            <option value="">— Chọn tỉnh/thành phố —</option>
            {filteredProvinces.map((province) => (
              <option key={province.id} value={province.id}>
                {province.name}
              </option>
            ))}
          </select>
          {fieldError('provinceCode') && (
            <p className="text-xs text-red-500">{fieldError('provinceCode')}</p>
          )}
        </div>

        <div className="space-y-2">
          <label className="block text-xs font-medium text-gray-600">
            Phường/Xã <span className="text-red-500">*</span>
          </label>
          <input
            type="search"
            value={wardSearch}
            onChange={(e) => setWardSearch(e.target.value)}
            placeholder="Tìm phường/xã..."
            disabled={form.selectedProvinceId == null || wardsLoading}
            className="w-full rounded border border-[#D8DEE6] bg-white px-3 py-2 text-sm focus:outline-none focus:ring-2 focus:ring-[#1E3A5F] disabled:opacity-50"
          />
          <select
            value={form.wardCode}
            onChange={(e) => handleWardChange(e.target.value)}
            disabled={form.selectedProvinceId == null || wardsLoading}
            className={`${selectClass} ${fieldError('wardCode') ? 'border-red-400' : ''}`}
          >
            <option value="">— Chọn phường/xã —</option>
            {filteredWards.map((ward) => (
              <option key={ward.id} value={ward.code}>
                {ward.name}
              </option>
            ))}
          </select>
          {fieldError('wardCode') && (
            <p className="text-xs text-red-500">{fieldError('wardCode')}</p>
          )}
        </div>

        <button
          type="button"
          onClick={handleGeo}
          disabled={geoLoading || provincesLoading}
          className="flex items-center gap-2 text-sm text-[#1E3A5F] hover:underline disabled:opacity-50"
        >
          {geoLoading ? (
            <Loader2 className="h-4 w-4 animate-spin" />
          ) : (
            <Navigation className="h-4 w-4" />
          )}
          {geoLoading ? 'Đang xác định vị trí...' : 'Dùng vị trí hiện tại (GPS)'}
        </button>

        <div
          className={`rounded-lg border-2 bg-[#f8fafc] p-4 space-y-2 ${
            fieldError('addressText')
              ? 'border-red-300'
              : 'border-[#1E3A5F]/25 border-dashed'
          }`}
        >
          <label
            htmlFor="report-address-text"
            className="block text-sm font-medium text-[#1E3A5F]"
          >
            Địa chỉ cụ thể <span className="text-red-500">*</span>
          </label>
          <p className="text-xs text-gray-500">
            Số nhà, tên đường, hẻm/ngõ hoặc mốc gần hiện trường
          </p>
          <input
            id="report-address-text"
            type="text"
            value={form.addressText}
            onChange={(e) => setForm((f) => ({ ...f, addressText: e.target.value }))}
            onBlur={() => touch('addressText')}
            placeholder="Ví dụ: 235 Nguyễn Trãi, hẻm 189"
            className={`w-full rounded border bg-white px-3 py-3 text-sm focus:outline-none focus:ring-2 focus:ring-[#1E3A5F] ${
              fieldError('addressText') ? 'border-red-400' : 'border-[#D8DEE6]'
            }`}
          />
          {fieldError('addressText') && (
            <p className="text-xs text-red-500">{fieldError('addressText')}</p>
          )}
        </div>
      </section>

      {/* Section: Thời gian */}
      <section ref={sectionRefs.incidentDate} className="rounded-lg border border-[#D8DEE6] bg-white p-5 space-y-3">
        <h2 className="text-base font-semibold text-[#1E3A5F]">Thời gian xảy ra <span className="text-red-500">*</span></h2>
        <div className="grid grid-cols-2 gap-3">
          <div>
            <label className="mb-1 block text-xs font-medium text-gray-600">Ngày</label>
            <input
              type="date"
              value={form.incidentDate}
              max={today()}
              onChange={(e) => {
                setForm((f) => ({ ...f, incidentDate: e.target.value }));
                setServerErrors((s) => ({ ...s, incidentDate: undefined }));
              }}
              onBlur={() => touch('incidentDate')}
              className={`w-full rounded border bg-[#f8fafc] px-3 py-2.5 text-sm focus:outline-none focus:ring-2 focus:ring-[#1E3A5F] ${
                fieldError('incidentDate') ? 'border-red-400' : 'border-[#D8DEE6]'
              }`}
            />
            {fieldError('incidentDate') ? (
              <p className="mt-1 text-xs text-red-500">{fieldError('incidentDate')}</p>
            ) : (
              <p className="mt-1 text-xs text-gray-400">Định dạng: DD/MM/YYYY</p>
            )}
          </div>
          <div>
            <label className="mb-1 block text-xs font-medium text-gray-600">Giờ (24h)</label>
            <input
              type="time"
              value={form.incidentTime}
              onChange={(e) => {
                setForm((f) => ({ ...f, incidentTime: e.target.value }));
                setServerErrors((s) => ({ ...s, incidentTime: undefined }));
              }}
              onBlur={() => touch('incidentTime')}
              className={`w-full rounded border bg-[#f8fafc] px-3 py-2.5 text-sm focus:outline-none focus:ring-2 focus:ring-[#1E3A5F] ${
                fieldError('incidentTime') ? 'border-red-400' : 'border-[#D8DEE6]'
              }`}
            />
            {fieldError('incidentTime') ? (
              <p className="mt-1 text-xs text-red-500">{fieldError('incidentTime')}</p>
            ) : (
              <p className="mt-1 text-xs text-gray-400">Định dạng: HH:MM</p>
            )}
          </div>
        </div>
      </section>

      {/* Section: Tính chất vụ việc */}
      <section ref={sectionRefs.categoryCode} className="rounded-lg border border-[#D8DEE6] bg-white p-5 space-y-3">
        <h2 className="text-base font-semibold text-[#1E3A5F]">
          Tính chất vụ việc <span className="text-red-500">*</span>
        </h2>
        <select
          value={form.categoryCode}
          onChange={(e) => setForm((f) => ({ ...f, categoryCode: e.target.value }))}
          onBlur={() => touch('categoryCode')}
          disabled={categoriesLoading}
          className={`${selectClass} ${
            fieldError('categoryCode') ? 'border-red-400' : ''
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
          <p className="text-xs text-red-500">{fieldError('categoryCode')}</p>
        )}
      </section>

      {/* Section: Tình huống khẩn cấp */}
      <section className="rounded-lg border border-[#D8DEE6] bg-white p-5 space-y-3">
        <h2 className="text-base font-semibold text-[#1E3A5F]">Tình huống</h2>
        <p className="text-xs text-gray-500">Chọn các yếu tố áp dụng để hệ thống đánh giá mức độ ưu tiên.</p>
        {[
          { field: 'hasWeapon', label: 'Có liên quan đến vũ khí' },
          { field: 'isHappeningNow', label: 'Sự việc đang xảy ra ngay lúc này' },
          { field: 'hasInjuredPeople', label: 'Có người bị thương' },
        ].map(({ field, label }) => (
          <label key={field} className="flex items-center gap-3 cursor-pointer">
            <input
              type="checkbox"
              checked={form[field as keyof FormState] as boolean}
              onChange={(e) => setForm((f) => ({ ...f, [field]: e.target.checked }))}
              className="h-4 w-4 rounded border-gray-300 text-[#1E3A5F] accent-[#1E3A5F]"
            />
            <span className="text-sm text-gray-700">{label}</span>
          </label>
        ))}
      </section>

      {/* Section: Mô tả */}
      <section ref={sectionRefs.description} className="rounded-lg border border-[#D8DEE6] bg-white p-5 space-y-3">
        <h2 className="text-base font-semibold text-[#1E3A5F]">Mô tả <span className="text-red-500">*</span></h2>
        <div>
          <textarea
            value={form.description}
            onChange={(e) => setForm((f) => ({ ...f, description: e.target.value }))}
            onBlur={() => touch('description')}
            rows={5}
            placeholder="Mô tả cụ thể những gì đã xảy ra, đặc điểm đối tượng, thiệt hại (nếu có)..."
            className={`w-full resize-none rounded border bg-[#f8fafc] px-3 py-3 text-sm focus:outline-none focus:ring-2 focus:ring-[#1E3A5F] ${
              fieldError('description') ? 'border-red-400' : 'border-[#D8DEE6]'
            }`}
          />
          <div className="mt-1 flex justify-between">
            {fieldError('description') ? (
              <p className="text-xs text-red-500">{fieldError('description')}</p>
            ) : (
              <p className="text-xs text-gray-400">Tối thiểu 10 ký tự</p>
            )}
            <p className="text-xs text-gray-400">{form.description.length} ký tự</p>
          </div>
        </div>
      </section>

      {/* Section: Bằng chứng (optional) */}
      <section className="rounded-lg border border-[#D8DEE6] bg-white p-5 space-y-3">
        <h2 className="text-base font-semibold text-[#1E3A5F]">
          Bằng chứng{' '}
          <span className="text-sm font-normal text-gray-400">(tùy chọn)</span>
        </h2>
        <p className="text-xs text-gray-500">{EVIDENCE_OVERSIZE_HINT}</p>
        <label className="flex cursor-pointer flex-col items-center justify-center rounded-lg border-2 border-dashed border-[#D8DEE6] bg-[#f8fafc] px-4 py-6 text-center hover:border-[#1E3A5F]/40">
          <Paperclip className="mb-2 h-6 w-6 text-gray-400" />
          <span className="text-sm text-gray-600">Chọn ảnh hoặc video đính kèm (tối đa 100MB/tệp)</span>
          <input
            type="file"
            multiple
            accept="image/*,video/*"
            className="hidden"
            onChange={handleFileAdd}
          />
        </label>
        {evidenceFiles.length > 0 && (
          <ul className="space-y-2">
            {evidenceFiles.map((file, index) => (
              <li
                key={`${file.name}-${index}`}
                className="flex items-center gap-2 rounded border border-[#D8DEE6] bg-white px-3 py-2 text-sm"
              >
                <Paperclip className="h-4 w-4 shrink-0 text-gray-400" />
                <span className="flex-1 truncate text-gray-700">{file.name}</span>
                <button
                  type="button"
                  onClick={() => handleRemoveFile(index)}
                  className="rounded p-1 text-gray-400 hover:text-red-500"
                  aria-label="Xóa tệp"
                >
                  <X className="h-4 w-4" />
                </button>
              </li>
            ))}
          </ul>
        )}
        {evidenceFileError && (
          <p className="text-xs text-amber-700">{evidenceFileError}</p>
        )}
      </section>

      {/* Summary review */}
      <div className="rounded-lg border border-[#D8DEE6] bg-[#F4F6F9] p-4 space-y-3">
        <h3 className="text-sm font-semibold text-[#1E3A5F]">Xem lại thông tin</h3>
        <dl className="space-y-2 text-sm">
          <div className="flex gap-2">
            <dt className="w-24 shrink-0 text-gray-500">Địa điểm</dt>
            <dd className="text-gray-800">
              {[form.addressText, selectedWardName, selectedProvinceName].filter(Boolean).join(', ') || '—'}
            </dd>
          </div>
          <div className="flex gap-2">
            <dt className="w-24 shrink-0 text-gray-500">Thời gian</dt>
            <dd className="text-gray-800">
              {form.incidentDate && form.incidentTime
                ? `${form.incidentDate.split('-').reverse().join('/')} ${form.incidentTime}`
                : '—'}
            </dd>
          </div>
          <div className="flex gap-2">
            <dt className="w-24 shrink-0 text-gray-500">Loại</dt>
            <dd className="text-gray-800">{selectedCategoryName || '—'}</dd>
          </div>
          <div className="flex gap-2">
            <dt className="w-24 shrink-0 text-gray-500">Mô tả</dt>
            <dd className="line-clamp-2 text-gray-800">{form.description.trim() || '—'}</dd>
          </div>
          {evidenceFiles.length > 0 && (
            <div className="flex gap-2">
              <dt className="w-24 shrink-0 text-gray-500">Bằng chứng</dt>
              <dd className="text-gray-800">{evidenceFiles.length} tệp</dd>
            </div>
          )}
        </dl>
      </div>

      {submitError && (
        <div className="flex items-start gap-2 rounded-md border border-red-200 bg-red-50 px-3 py-3 text-sm text-red-700">
          <AlertCircle className="h-4 w-4 shrink-0 mt-0.5" />
          <span>{submitError}</span>
        </div>
      )}

      <button
        type="button"
        onClick={handleSubmit}
        disabled={submitting}
        className="h-12 w-full rounded-md bg-[#1E3A5F] text-sm font-medium text-white transition-colors hover:bg-[#16304f] disabled:opacity-60 flex items-center justify-center gap-2"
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
        className="w-full py-1 text-center text-sm text-gray-400 hover:text-gray-600"
      >
        Hủy
      </button>
    </div>
  );
}
