import {
  MUTATION_CONFLICT_COPY,
  type MutationConflictKind,
} from '@/features/internal/caseMutationErrors';
import { Button } from '@/components/ui/button';
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
} from '@/components/ui/dialog';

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
    <Dialog open={open} onOpenChange={onOpenChange}>
      <DialogContent>
        <DialogHeader>
          <DialogTitle>{copy.title}</DialogTitle>
          <DialogDescription>{copy.description}</DialogDescription>
        </DialogHeader>
        <DialogFooter className="gap-2 sm:gap-0">
          <Button type="button" variant="outline" onClick={() => onOpenChange(false)}>
            Đóng
          </Button>
          <Button
            type="button"
            onClick={() => {
              onRefresh();
              onOpenChange(false);
            }}
          >
            {copy.refreshLabel}
          </Button>
        </DialogFooter>
      </DialogContent>
    </Dialog>
  );
}
