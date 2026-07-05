import { AppUserAvatar } from '@/shared/components/app';

type UserAvatarProps = {
  name: string;
  size?: 'sm' | 'md';
  variant?: 'dark' | 'primary';
};

export function UserAvatar({ name, size = 'md', variant = 'primary' }: UserAvatarProps) {
  return <AppUserAvatar name={name} size={size} variant={variant} />;
}
