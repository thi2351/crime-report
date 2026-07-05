type SectionLabelProps = {
  children: React.ReactNode;
  optional?: string;
  className?: string;
};

export function SectionLabel({ children, optional, className = '' }: SectionLabelProps) {
  return (
    <div className={`mb-3 flex items-baseline gap-2 ${className}`}>
      <div className="text-[11px] font-semibold uppercase tracking-wider text-muted-foreground">
        {children}
      </div>
      {optional && <div className="text-[11px] text-muted-foreground/80">{optional}</div>}
    </div>
  );
}
