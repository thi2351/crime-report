import { AppTabs } from '@/shared/components/app';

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
  return <AppTabs tabs={tabs} activeId={activeId} onChange={onChange} className={className} />;
}
