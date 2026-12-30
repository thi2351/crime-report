import { INTERNAL_STATUS_LABELS } from '@/features/internal/internalCaseUi';

export type CaseEventDetailItem = {
  label: string;
  value: unknown;
};

export type CaseEventView = {
  id: string | null;
  caseId: string;
  eventType: string;
  title: string;
  description: string;
  actorName: string;
  actorRole: string;
  createdAt: string;
  icon: string;
  severity: string;
  details: CaseEventDetailItem[];
  /** Raw status codes, set only for STATUS_CHANGED entries. */
  fromStatus?: string | null;
  toStatus?: string | null;
};

export type ActivityLogKind =
  | 'submitted'
  | 'status'
  | 'transfer'
  | 'routing'
  | 'assignment'
  | 'evidence'
  | 'staff'
  | 'note'
  | 'other';

export type ActivityLogLine = {
  key: string;
  createdAt: string;
  sentence: string;
  reason?: string | null;
  kind: ActivityLogKind;
  noteVersionLink?: { noteId: string; version: number };
};

function eventKind(eventType: string): ActivityLogKind {
  switch (eventType) {
    case 'CASE_SUBMITTED':
      return 'submitted';
    case 'STATUS_CHANGED':
    case 'CASE_CLAIMED':
    case 'CASE_OPENED':
    case 'CASE_CLOSED':
      return 'status';
    case 'INVESTIGATION_HANDOFF':
    case 'UNIT_TRANSFERRED':
      return 'transfer';
    case 'ROUTING_REQUESTED':
    case 'ROUTING_ACCEPTED':
    case 'ROUTING_REJECTED':
      return 'routing';
    case 'OFFICER_ASSIGNED':
    case 'PRIMARY_REASSIGNED':
      return 'assignment';
    case 'EVIDENCE_ADDED':
      return 'evidence';
    case 'NOTE_CREATED':
    case 'NOTE_UPDATED':
      return 'note';
    case 'STAFF_ADDED':
    case 'STAFF_REMOVED':
      return 'staff';
    default:
      return 'other';
  }
}

const ACTIVITY_VERB_MARKERS = [
  ' chuyển trạng thái',
  ' chuyển vụ việc',
  ' gửi tin báo',
  ' phân công',
  ' tải lên',
  ' yêu cầu',
  ' chấp nhận',
  ' từ chối',
  ' thêm nhân sự',
  ' gỡ nhân sự',
  ' đổi cán bộ',
  ' mở hồ sơ',
  ' cập nhật',
  ' thêm ghi chú',
  ' nhận xử lý',
] as const;

/** Split "actor action…" for typographic emphasis in the timeline UI. */
export function splitActivitySentence(sentence: string): { actor: string; action: string } {
  for (const marker of ACTIVITY_VERB_MARKERS) {
    const idx = sentence.indexOf(marker);
    if (idx > 0) {
      return {
        actor: sentence.slice(0, idx),
        action: sentence.slice(idx + 1).trim(),
      };
    }
  }
  return { actor: '', action: sentence };
}

function formatDetailValue(value: unknown): string {
  if (value == null) return '';
  if (typeof value === 'string') return value;
  if (typeof value === 'number') return String(value);
  return JSON.stringify(value);
}

function detailValue(entry: CaseEventView, label: string): string | null {
  const item = entry.details.find((d) => d.label === label);
  if (!item) return null;
  const value = formatDetailValue(item.value);
  return value || null;
}

function appendReason(sentence: string, reason: string | null): string {
  if (!reason?.trim()) return sentence;
  return `${sentence} — ${reason.trim()}`;
}

function sameActor(a: CaseEventView, b: CaseEventView): boolean {
  return a.actorName === b.actorName;
}

function sameTimestamp(a: CaseEventView, b: CaseEventView): boolean {
  return a.createdAt === b.createdAt;
}

function isStatusChange(entry: CaseEventView | undefined): entry is CaseEventView {
  return entry?.eventType === 'STATUS_CHANGED';
}

/** Labels to codes, for responses without status codes. Both handoff labels have been in use. */
const STATUS_CODE_BY_LABEL: Record<string, string> = {
  ...Object.fromEntries(
    Object.entries(INTERNAL_STATUS_LABELS).map(([code, label]) => [label, code]),
  ),
  'Đã chuyển điều tra': 'TRANSFERRED_TO_INVESTIGATION',
};

function hasStatusCodes(entry: CaseEventView): boolean {
  return Boolean(entry.fromStatus || entry.toStatus);
}

/** Statuses to compare: the raw codes, or the detail labels only when both codes are absent. */
function statusTransition(entry: CaseEventView): { from: string | null; to: string | null } {
  if (hasStatusCodes(entry)) {
    return { from: entry.fromStatus ?? null, to: entry.toStatus ?? null };
  }
  const from = detailValue(entry, 'Từ');
  const to = detailValue(entry, 'Sang');
  return {
    from: from && (STATUS_CODE_BY_LABEL[from] ?? from),
    to: to && (STATUS_CODE_BY_LABEL[to] ?? to),
  };
}

function isClaimStatusPair(claim: CaseEventView, status: CaseEventView | undefined): boolean {
  if (!isStatusChange(status)) return false;
  if (!sameActor(claim, status) || !sameTimestamp(claim, status)) return false;
  const { from, to } = statusTransition(status);
  return from === 'NEW' && to === 'VERIFYING';
}

function isHandoffStatusPair(handoff: CaseEventView, status: CaseEventView): boolean {
  if (status.eventType !== 'STATUS_CHANGED') return false;
  if (!sameActor(handoff, status) || !sameTimestamp(handoff, status)) return false;
  return statusTransition(status).to === 'TRANSFERRED_TO_INVESTIGATION';
}

function shouldHideEntry(entry: CaseEventView): boolean {
  if (entry.eventType === 'CASE_QUEUED') {
    return true;
  }
  if (entry.eventType !== 'STATUS_CHANGED') {
    return false;
  }
  const { from, to } = statusTransition(entry);
  if (!from && to === 'NEW') {
    return true;
  }
  if (from && to && from === to) {
    return true;
  }
  if (!hasStatusCodes(entry) && entry.description.startsWith('Trạng thái hồ sơ: Mới')) {
    return true;
  }
  return false;
}

function formatClaimStatusMerge(status: CaseEventView, claim: CaseEventView): ActivityLogLine {
  const from = detailValue(status, 'Từ') ?? 'Mới';
  const to = detailValue(status, 'Sang') ?? 'Đang xác minh';
  return {
    key: `${status.createdAt}-claim-status-${status.id ?? claim.id}`,
    createdAt: status.createdAt,
    sentence: `${status.actorName} chuyển trạng thái ${from} sang ${to}`,
    reason: `${claim.actorName} nhận xử lý vụ việc`,
    kind: 'status',
  };
}

function formatHandoffStatusMerge(status: CaseEventView, handoff: CaseEventView): ActivityLogLine {
  const unit = detailValue(handoff, 'Đơn vị điều tra');
  const officer = detailValue(handoff, 'Cán bộ được gán');
  const noteReason = detailValue(handoff, 'Lý do') ?? detailValue(status, 'Lý do');
  const from = detailValue(status, 'Từ') ?? 'Đang xác minh';
  const to = detailValue(status, 'Sang') ?? 'Chuyển điều tra';

  let reason = `${handoff.actorName} chuyển vụ việc sang điều tra`;
  if (unit) {
    reason += ` tại ${unit}`;
  }
  if (officer) {
    reason += `, phân công ${officer}`;
  }
  if (noteReason?.trim()) {
    reason += ` — ${noteReason.trim()}`;
  }

  return {
    key: `${status.createdAt}-handoff-status-${status.id ?? handoff.id}`,
    createdAt: status.createdAt,
    sentence: `${status.actorName} chuyển trạng thái ${from} sang ${to}`,
    reason,
    kind: 'transfer',
  };
}

function formatStatusChanged(entry: CaseEventView): string {
  const from = detailValue(entry, 'Từ');
  const to = detailValue(entry, 'Sang');
  const reason = detailValue(entry, 'Lý do');

  if (from && to) {
    return appendReason(
      `${entry.actorName} chuyển trạng thái từ ${from} sang ${to}`,
      reason,
    );
  }
  if (to) {
    return appendReason(`${entry.actorName} đặt trạng thái hồ sơ thành ${to}`, reason);
  }
  return entry.description.trim() || `${entry.actorName} ${entry.title.toLowerCase()}`;
}

function formatOfficerAssigned(entry: CaseEventView): string {
  const officer = detailValue(entry, 'Cán bộ');
  const unit = detailValue(entry, 'Đơn vị');
  const reason = detailValue(entry, 'Lý do phân công');

  let sentence: string;
  if (officer && unit) {
    sentence = `${entry.actorName} phân công ${officer} tại ${unit}`;
  } else if (officer) {
    sentence = `${entry.actorName} phân công ${officer} xử lý vụ việc`;
  } else {
    sentence = `${entry.actorName} phân công cán bộ xử lý vụ việc`;
  }
  return appendReason(sentence, reason);
}

function formatEvidenceUploaded(entry: CaseEventView): string {
  const fileName = detailValue(entry, 'Tên tệp');
  if (fileName) {
    return `${entry.actorName} tải lên bằng chứng ${fileName}`;
  }
  return `${entry.actorName} tải lên bằng chứng mới`;
}

function formatRouting(entry: CaseEventView): string {
  const reason = detailValue(entry, 'Lý do');
  const desc = entry.description.trim();
  if (desc.startsWith(entry.actorName)) {
    return appendReason(desc, reason);
  }
  return appendReason(`${entry.actorName} ${desc.charAt(0).toLowerCase()}${desc.slice(1)}`, reason);
}

function noteVersionLinkFromEntry(entry: CaseEventView): ActivityLogLine['noteVersionLink'] {
  const noteId = detailValue(entry, 'noteId');
  if (!noteId) return undefined;
  if (entry.eventType === 'NOTE_CREATED') {
    return { noteId, version: 1 };
  }
  if (entry.eventType !== 'NOTE_UPDATED') return undefined;
  const fromVersion = detailValue(entry, 'fromVersion');
  if (!fromVersion) return undefined;
  const version = Number(fromVersion);
  if (Number.isNaN(version)) return undefined;
  return { noteId, version };
}

function formatNoteUpdated(entry: CaseEventView): string {
  const from = detailValue(entry, 'fromVersion');
  const to = detailValue(entry, 'toVersion');
  if (from && to) {
    return `${entry.actorName} cập nhật ghi chú nội bộ (phiên bản ${from} → ${to})`;
  }
  return `${entry.actorName} cập nhật ghi chú nội bộ`;
}

function formatActivitySentence(entry: CaseEventView): string {
  const desc = entry.description.trim();

  switch (entry.eventType) {
    case 'STATUS_CHANGED':
      return formatStatusChanged(entry);
    case 'OFFICER_ASSIGNED':
      return formatOfficerAssigned(entry);
    case 'EVIDENCE_ADDED':
      return formatEvidenceUploaded(entry);
    case 'NOTE_CREATED':
      return `${entry.actorName} thêm ghi chú nội bộ`;
    case 'NOTE_UPDATED':
      return formatNoteUpdated(entry);
    case 'CASE_SUBMITTED':
      return desc || `${entry.actorName} gửi tin báo mới`;
    case 'CASE_CLAIMED':
      return desc.startsWith(entry.actorName)
        ? desc
        : `${entry.actorName} nhận xử lý vụ việc`;
    case 'INVESTIGATION_HANDOFF': {
      const unit = detailValue(entry, 'Đơn vị điều tra');
      const officer = detailValue(entry, 'Cán bộ được gán');
      const reason = detailValue(entry, 'Lý do');
      let sentence = `${entry.actorName} chuyển vụ việc sang điều tra`;
      if (unit) {
        sentence += ` tại ${unit}`;
      }
      if (officer) {
        sentence += `, phân công ${officer}`;
      }
      return appendReason(sentence, reason);
    }
    case 'ROUTING_REQUESTED':
    case 'ROUTING_ACCEPTED':
    case 'ROUTING_REJECTED':
      return formatRouting(entry);
    case 'STAFF_ADDED':
      return desc.startsWith(entry.actorName)
        ? desc
        : `${entry.actorName} thêm nhân sự hỗ trợ vào vụ việc`;
    case 'STAFF_REMOVED':
      return desc.startsWith(entry.actorName)
        ? desc
        : `${entry.actorName} gỡ nhân sự khỏi vụ việc`;
    case 'PRIMARY_REASSIGNED':
      return desc.startsWith(entry.actorName)
        ? desc
        : `${entry.actorName} đổi cán bộ phụ trách chính`;
    case 'CASE_OPENED':
      return desc.startsWith(entry.actorName)
        ? desc
        : `${entry.actorName} mở hồ sơ để xác minh`;
    case 'CASE_CLOSED': {
      const typeLabel = detailValue(entry, 'Loại đóng');
      const sequence = detailValue(entry, 'Phiên bản kết quả');
      let sentence = `${entry.actorName} đóng hồ sơ vụ việc`;
      if (typeLabel) {
        sentence += ` (${typeLabel})`;
      }
      if (sequence) {
        sentence += ` — phiên bản ${sequence}`;
      }
      return sentence;
    }
    case 'CASE_FIELD_UPDATED':
      return desc || `${entry.actorName} cập nhật thông tin vụ việc`;
    default:
      if (desc.startsWith(entry.actorName)) {
        return desc;
      }
      if (desc) {
        return `${entry.actorName} — ${desc}`;
      }
      return `${entry.actorName} — ${entry.title}`;
  }
}

/** Filter noise, merge related events, render one full sentence per row. */
export function buildInternalActivityLog(entries: CaseEventView[]): ActivityLogLine[] {
  const filtered = entries.filter((entry) => !shouldHideEntry(entry));
  const lines: ActivityLogLine[] = [];

  for (let i = 0; i < filtered.length; i += 1) {
    const entry = filtered[i];
    const next = filtered[i + 1];

    if (entry.eventType === 'CASE_CLAIMED' && next && isClaimStatusPair(entry, next)) {
      lines.push(formatClaimStatusMerge(next, entry));
      i += 1;
      continue;
    }

    if (entry.eventType === 'STATUS_CHANGED' && next?.eventType === 'CASE_CLAIMED' && isClaimStatusPair(next, entry)) {
      lines.push(formatClaimStatusMerge(entry, next));
      i += 1;
      continue;
    }

    if (entry.eventType === 'INVESTIGATION_HANDOFF' && next && isHandoffStatusPair(entry, next)) {
      lines.push(formatHandoffStatusMerge(next, entry));
      i += 1;
      continue;
    }

    if (entry.eventType === 'STATUS_CHANGED' && next?.eventType === 'INVESTIGATION_HANDOFF' && isHandoffStatusPair(next, entry)) {
      lines.push(formatHandoffStatusMerge(entry, next));
      i += 1;
      continue;
    }

    lines.push({
      key: `${entry.createdAt}-${entry.eventType}-${entry.id ?? i}`,
      createdAt: entry.createdAt,
      sentence: formatActivitySentence(entry),
      kind: eventKind(entry.eventType),
      noteVersionLink: noteVersionLinkFromEntry(entry),
    });
  }

  return lines;
}
