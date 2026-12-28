import {
  MUTATION_CONFLICT_COPY,
  type MutationConflictKind,
} from '@/features/internal/caseMutationErrors';
import { AppButton, AppDialog } from '@/shared/components/app';

export function VersionConflictDialog({
  open,
  kind,
  onOpenChange,
  onRefresh,
}: {
  open: boolean;
  kind: MutationConflictKind;
  onOpenChange: (open: boolean) => void;
  onRefresh: () => void;
}) {
  const copy = MUTATION_CONFLICT_COPY[kind];

  return (
    <AppDialog
      open={open}
      onClose={() => onOpenChange(false)}
      title={copy.title}
      description={copy.description}
      maxWidth="xs"
      actions={
        <>
          <AppButton variant="text" onClick={() => onOpenChange(false)}>
            Đóng
          </AppButton>
          <AppButton
            variant="contained"
            onClick={() => {
              onRefresh();
              onOpenChange(false);
            }}
          >
            {copy.refreshLabel}
          </AppButton>
        </>
      }
    >
      {''}
    </AppDialog>
  );
}
