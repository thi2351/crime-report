import type { ReactNode } from 'react';
import { Briefcase, Shield, UserCheck, Users } from 'lucide-react';

import type { DispatchMatrix } from '@/features/internal/api/dutyShiftApi';

const COPY = {
  title: 'Tình hình hiện tại',
  statOnDuty: 'Số cán bộ đang trực',
  statDutyOfficer: 'Số cán bộ trực ban',
  statInvestigator: 'Số điều tra viên',
  statOpenCases: 'Số vụ việc đang mở',
  empty: 'Hiện không có cán bộ đang trực tại đơn vị này.',
} as const;

type StatTileProps = {
  label: string;
  value: number;
  icon: ReactNode;
  accent?: string;
};

function StatTile({ label, value, icon, accent = 'text-primary' }: StatTileProps) {
  return (
    <div className="rounded-lg border border-border bg-background/60 px-3 py-2.5">
      <div className="mb-1 flex items-center gap-1.5 text-[10px] font-medium uppercase tracking-wide text-muted-foreground">
        <span className={accent}>{icon}</span>
        {label}
      </div>
      <p className={`text-xl font-bold tabular-nums ${accent}`}>{value}</p>
    </div>
  );
}

export function DutyShiftLiveDashboard({ matrix }: { matrix: DispatchMatrix }) {
  const activeOfficers = matrix.officers.filter((o) => o.activeNow);
  const dutyOfficerCount = activeOfficers.filter((o) => o.roleOnDuty === 'DUTY_OFFICER').length;
  const investigatorCount = activeOfficers.filter((o) => o.roleOnDuty === 'INVESTIGATOR').length;
  const totalOpenCases = activeOfficers.reduce((sum, o) => sum + o.openCaseCount, 0);

  return (
    <section className="mb-4 rounded-lg border border-border bg-card p-4 shadow-sm">
      <div className="mb-3 flex flex-wrap items-baseline justify-between gap-2">
        <h2 className="text-sm font-bold text-foreground">{COPY.title}</h2>
      </div>

      <div className="grid grid-cols-2 gap-2 sm:grid-cols-4">
        <StatTile
          label={COPY.statOnDuty}
          value={activeOfficers.length}
          icon={<Users className="h-3.5 w-3.5" />}
        />
        <StatTile
          label={COPY.statDutyOfficer}
          value={dutyOfficerCount}
          icon={<Shield className="h-3.5 w-3.5" />}
          accent="text-emerald-700"
        />
        <StatTile
          label={COPY.statInvestigator}
          value={investigatorCount}
          icon={<UserCheck className="h-3.5 w-3.5" />}
          accent="text-blue-700"
        />
        <StatTile
          label={COPY.statOpenCases}
          value={totalOpenCases}
          icon={<Briefcase className="h-3.5 w-3.5" />}
          accent="text-amber-700"
        />
      </div>

      {activeOfficers.length === 0 && (
        <p className="mt-3 text-sm text-muted-foreground">{COPY.empty}</p>
      )}
    </section>
  );
}
