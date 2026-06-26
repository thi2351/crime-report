type CrmsLogoProps = {
  variant?: 'light' | 'dark';
  size?: 'sm' | 'md';
  showLabel?: boolean;
};

function ShieldIcon({ className }: { className?: string }) {
  return (
    <svg className={className} viewBox="0 0 18 20" fill="none" aria-hidden>
      <path
        d="M9 0L0 3.6V9C0 14.06 3.87 18.79 9 20C14.13 18.79 18 14.06 18 9V3.6L9 0Z"
        fill="currentColor"
        className="text-accent"
      />
      <path
        d="M7 10.5L5.5 9L4.5 10L7 12.5L14 5.5L13 4.5L7 10.5Z"
        fill="white"
      />
    </svg>
  );
}

export function CrmsLogo({ variant = 'dark', size = 'md', showLabel = true }: CrmsLogoProps) {
  const boxSize = size === 'sm' ? 'h-7 w-7' : 'h-8 w-8';
  const iconSize = size === 'sm' ? 'h-[13px] w-[13px]' : 'h-4 w-4';
  const isLight = variant === 'light';

  return (
    <div className="flex items-center gap-2">
      <div
        className={`${boxSize} flex shrink-0 items-center justify-center rounded-md ${
          isLight
            ? 'border border-accent/30 bg-accent/10'
            : 'bg-primary'
        }`}
      >
        <ShieldIcon className={iconSize} />
      </div>
      {showLabel && (
        <span
          className={`font-mono-case text-xs font-bold tracking-widest ${
            isLight ? 'text-white/85' : 'text-primary'
          }`}
        >
          CRMS
        </span>
      )}
    </div>
  );
}
