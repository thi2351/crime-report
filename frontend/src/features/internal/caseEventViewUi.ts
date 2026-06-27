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
};

const ICON_LABELS: Record<string, string> = {
  'case-created': '●',
  'status-change': '↔',
  'case-opened': '◉',
  assignment: '👤',
  routing: '⇄',
  transfer: '→',
  evidence: '📎',
  edit: '✎',
  default: '•',
};

export function caseEventIcon(icon: string): string {
  return ICON_LABELS[icon] ?? ICON_LABELS.default;
}

export function formatDetailValue(value: unknown): string {
  if (value == null) return '';
  if (typeof value === 'string') return value;
  if (typeof value === 'number') return String(value);
  return JSON.stringify(value);
}
