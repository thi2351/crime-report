import { cn } from '@/lib/utils';

export type UnderlineTab = {
  id: string;
  label: string;
  count?: number;
};

type UnderlineTabsProps = {
  tabs: UnderlineTab[];
  activeId: string;
  onChange: (id: string) => void;
  className?: string;
};

export function UnderlineTabs({ tabs, activeId, onChange, className }: UnderlineTabsProps) {
  return (
    <div className={cn('flex border-b border-border overflow-x-auto', className)}>
      {tabs.map((tab) => {
        const active = tab.id === activeId;
        return (
          <button
            key={tab.id}
            type="button"
            onClick={() => onChange(tab.id)}
            className={cn(
              'flex shrink-0 items-center gap-1.5 border-b-2 -mb-px px-3.5 py-2 text-[12.5px] whitespace-nowrap transition-colors',
              active
                ? 'border-foreground font-semibold text-foreground'
                : 'border-transparent font-medium text-muted-foreground hover:text-foreground',
            )}
          >
            {tab.label}
            {tab.count !== undefined && (
              <span
                className={cn(
                  'rounded px-1.5 text-[10.5px] font-semibold',
                  active ? 'bg-border text-ink-secondary' : 'bg-border/60 text-muted-foreground',
                )}
              >
                {tab.count}
              </span>
            )}
          </button>
        );
      })}
    </div>
  );
}
