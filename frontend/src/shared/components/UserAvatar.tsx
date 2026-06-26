type UserAvatarProps = {
  name: string;
  size?: 'sm' | 'md';
  variant?: 'dark' | 'primary';
};

function initials(name: string): string {
  const parts = name.trim().split(/\s+/);
  if (parts.length === 0) return '?';
  if (parts.length === 1) return parts[0].charAt(0).toUpperCase();
  return (parts[0].charAt(0) + parts[parts.length - 1].charAt(0)).toUpperCase();
}

export function UserAvatar({ name, size = 'md', variant = 'primary' }: UserAvatarProps) {
  const dim = size === 'sm' ? 'h-7 w-7 text-xs' : 'h-8 w-8 text-xs';
  const bg =
    variant === 'dark'
      ? 'bg-white/10 text-white'
      : 'bg-primary text-primary-foreground';

  return (
    <div
      className={`${dim} ${bg} flex shrink-0 items-center justify-center rounded-full font-bold`}
      aria-hidden
    >
      {initials(name)}
    </div>
  );
}
