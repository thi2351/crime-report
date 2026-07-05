import { ApiError } from '@/shared/api/types';

export type MutationConflictKind = 'version' | 'assign_intent' | 'lock';

export function classifyMutationError(err: unknown): MutationConflictKind | null {
  if (!(err instanceof ApiError)) return null;
  for (const item of err.problem.errors ?? []) {
    if (item.field === 'reportCase' && item.code === 'version_conflict') {
      return 'version';
    }
    if (item.field === 'reportCase' && item.code === 'assign_intent_conflict') {
      return 'assign_intent';
    }
    if (item.field === 'lockToken' && item.code === 'not_owned') {
      return 'lock';
    }
  }
  if (err.status === 423) {
    return 'lock';
  }
  return null;
}

export const MUTATION_CONFLICT_COPY: Record<
  MutationConflictKind,
  { title: string; description: string; refreshLabel: string }
> = {
  version: {
    title: 'Hồ sơ đã được cập nhật',
    description:
      'Phiên bản hồ sơ trên máy bạn đã cũ. Tải lại dữ liệu mới nhất rồi thử lại thao tác.',
    refreshLabel: 'Tải lại',
  },
  assign_intent: {
    title: 'Đang phân công',
    description:
      'Một chỉ huy khác đang phân công hồ sơ này. Đợi vài giây, tải lại và thử lại.',
    refreshLabel: 'Tải lại',
  },
  lock: {
    title: 'Không thể chỉnh sửa',
    description:
      'Phiên khóa xác minh đã hết hạn hoặc cán bộ khác đang xác minh. Tải lại trang để đồng bộ.',
    refreshLabel: 'Tải lại',
  },
};
