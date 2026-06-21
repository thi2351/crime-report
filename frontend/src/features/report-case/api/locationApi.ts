import { apiClient } from '@/shared/api/apiClient';

export type ProvinceItem = {
  id: number;
  name: string;
  code: string;
  type: string;
};

export type WardItem = {
  id: number;
  name: string;
  code: string;
  slug: string;
  type: string;
};

export type ReverseGeocodeResult = {
  provinceName: string;
  wardName: string;
};

/** ISO 3166-2 → province short name (matches V10 `provinces.name`). Fallback: display_name parse. */
const ISO_TO_PROVINCE: Record<string, string> = {
  'VN-SG': 'Hồ Chí Minh',
  'VN-HN': 'Hà Nội',
  'VN-DN': 'Đà Nẵng',
  'VN-HP': 'Hải Phòng',
  'VN-CT': 'Cần Thơ',
  'VN-43': 'Huế',
  'VN-44': 'An Giang',
  'VN-54': 'Bắc Ninh',
  'VN-59': 'Cà Mau',
  'VN-04': 'Cao Bằng',
  'VN-33': 'Đắk Lắk',
  'VN-71': 'Điện Biên',
  'VN-39': 'Đồng Nai',
  'VN-45': 'Đồng Tháp',
  'VN-30': 'Gia Lai',
  'VN-23': 'Hà Tĩnh',
  'VN-66': 'Hưng Yên',
  'VN-34': 'Khánh Hòa',
  'VN-01': 'Lai Châu',
  'VN-35': 'Lâm Đồng',
  'VN-09': 'Lạng Sơn',
  'VN-02': 'Lào Cai',
  'VN-22': 'Nghệ An',
  'VN-18': 'Ninh Bình',
  'VN-68': 'Phú Thọ',
  'VN-29': 'Quảng Ngãi',
  'VN-13': 'Quảng Ninh',
  'VN-25': 'Quảng Trị',
  'VN-05': 'Sơn La',
  'VN-37': 'Tây Ninh',
  'VN-69': 'Thái Nguyên',
  'VN-21': 'Thanh Hóa',
  'VN-07': 'Tuyên Quang',
  'VN-49': 'Vĩnh Long',
};

/** Strip "Phường ", "Xã ", "Thành phố " etc. for matching against DVHC names. */
export function stripAdminPrefix(name: string): string {
  return name
    .replace(/^(Phường|Xã|Thị trấn|Thành phố|Tỉnh|P\.|X\.)\s+/iu, '')
    .trim();
}

function normalizeForMatch(name: string): string {
  return stripAdminPrefix(name).toLowerCase().trim();
}

export function fuzzyMatch<T extends { name: string }>(
  list: T[],
  query: string,
): T | undefined {
  const q = normalizeForMatch(query);
  if (!q) return undefined;
  return list.find((item) => {
    const n = normalizeForMatch(item.name);
    return n.includes(q) || q.includes(n);
  });
}

export function extractWardName(address: Record<string, string | undefined>): string {
  const raw =
    address.quarter ??
    address.suburb ??
    address.city_district ??
    address.village ??
    address.town ??
    '';
  return stripAdminPrefix(raw);
}

export function extractProvinceName(
  address: Record<string, string | undefined>,
  displayName: string,
): string {
  if (address.state) {
    return stripAdminPrefix(address.state);
  }

  const iso = address['ISO3166-2-lvl4'];
  if (iso && ISO_TO_PROVINCE[iso]) {
    return ISO_TO_PROVINCE[iso];
  }

  // Direct province-level city (Hà Nội, Huế…) — not legacy "Thành phố Thủ Đức"
  if (address.city && !/^Thành phố\s+(?!Hồ Chí Minh)/iu.test(address.city)) {
    return stripAdminPrefix(address.city);
  }

  // display_name: "…, Phường X, Thành phố Thủ Đức, Thành phố Hồ Chí Minh, …"
  const parts = displayName.split(',').map((p) => p.trim());
  for (let i = parts.length - 1; i >= 0; i--) {
    const part = parts[i];
    if (part === 'Việt Nam' || /^\d{5}$/.test(part)) continue;
    if (/^Thành phố\s+Hồ Chí Minh$/iu.test(part)) return 'Hồ Chí Minh';
    if (/^Thành phố\s+/iu.test(part) || /^Tỉnh\s+/iu.test(part)) {
      return stripAdminPrefix(part);
    }
    if (!/^Phường\s|^Xã\s|^Khu phố\s/iu.test(part) && part.length <= 30) {
      return stripAdminPrefix(part);
    }
  }

  return stripAdminPrefix(address.city ?? '');
}

export async function reverseGeocode(
  lat: number,
  lng: number,
): Promise<ReverseGeocodeResult> {
  const params = new URLSearchParams({
    lat: String(lat),
    lon: String(lng),
    format: 'json',
    'accept-language': 'vi',
    zoom: '18',
    addressdetails: '1',
  });

  const response = await fetch(
    `https://nominatim.openstreetmap.org/reverse?${params}`,
    {
      headers: {
        'User-Agent': 'crime-report-app/1.0',
        'Accept-Language': 'vi',
      },
    },
  );

  if (!response.ok) {
    throw new Error('Reverse geocoding failed');
  }

  const data = (await response.json()) as {
    display_name?: string;
    address?: Record<string, string | undefined>;
  };
  const address = data.address ?? {};
  const displayName = data.display_name ?? '';

  return {
    provinceName: extractProvinceName(address, displayName),
    wardName: extractWardName(address),
  };
}

export function listProvinces(): Promise<ProvinceItem[]> {
  return apiClient<ProvinceItem[]>('/api/public/provinces', { auth: false });
}

export function listWards(provinceId: number): Promise<WardItem[]> {
  return apiClient<WardItem[]>(`/api/public/wards?provinceId=${provinceId}`, { auth: false });
}

/** Resolve DVHC codes to display names for citizen case detail. */
export async function resolveLocationLabels(
  provinceCode: string | null,
  wardCode: string | null,
): Promise<{ provinceName: string | null; wardName: string | null }> {
  if (!provinceCode) {
    return { provinceName: null, wardName: null };
  }
  const provinces = await listProvinces();
  const province = provinces.find((p) => p.code === provinceCode);
  if (!province) {
    return { provinceName: null, wardName: null };
  }
  if (!wardCode) {
    return { provinceName: province.name, wardName: null };
  }
  const wards = await listWards(province.id);
  const ward = wards.find((w) => w.code === wardCode);
  return { provinceName: province.name, wardName: ward?.name ?? null };
}
