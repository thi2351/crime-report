import * as React from 'react';
import { ChevronLeft, ChevronRight } from 'lucide-react';

import { cn } from '@/lib/utils';
import { AppButton } from '@/shared/components/app';

type WeekNavigatorProps = React.ComponentProps<'div'> & {
  label: string;
  onPrevious: () => void;
  onNext: () => void;
  previousLabel?: string;
  nextLabel?: string;
};

function WeekNavigator({
  label,
  onPrevious,
  onNext,
  previousLabel = 'Tuần trước',
  nextLabel = 'Tuần sau',
  className,
  ...props
}: WeekNavigatorProps) {
  return (
    <div className={cn('flex items-center gap-2', className)} {...props}>
      <AppButton type="button" variant="outlined" onClick={onPrevious}>
        <ChevronLeft className="h-4 w-4" />
        {previousLabel}
      </AppButton>
      <span className="min-w-[180px] text-center text-sm font-bold text-foreground">{label}</span>
      <AppButton type="button" variant="outlined" onClick={onNext}>
        {nextLabel}
        <ChevronRight className="h-4 w-4" />
      </AppButton>
    </div>
  );
}

export { WeekNavigator };
