type StatusDotProps = {
  color: string;
  className?: string;
};

export function StatusDot({ color, className = '' }: StatusDotProps) {
  return (
    <span
      className={`mt-1.5 h-2 w-2 shrink-0 rounded-full ${className}`}
      style={{ backgroundColor: color }}
      aria-hidden
    />
  );
}
