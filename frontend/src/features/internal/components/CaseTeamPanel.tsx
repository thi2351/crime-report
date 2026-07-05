import { useState } from 'react';
import { Loader2, UserMinus, UserPlus } from 'lucide-react';
import { toast } from 'sonner';
import {
  addCaseStaff,
  assignPrimaryOfficer,
  removeCaseStaff,
  type InternalCaseDetail,
} from '@/features/internal/api/internalCaseApi';
import { canManageCaseTeam } from '@/features/internal/internalCaseAccess';
import { SectionLabel } from '@/shared/components/SectionLabel';
import { UserAvatar } from '@/shared/components/UserAvatar';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Label } from '@/components/ui/label';
import {
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
} from '@/components/ui/select';
import { apiErrorMessage } from '@/shared/api/apiError';
import { classifyMutationError, type MutationConflictKind } from '@/features/internal/caseMutationErrors';
import { VersionConflictDialog } from '@/features/internal/components/VersionConflictDialog';

const COPY = {
  title: 'Đội xử lý',
  empty: 'Chưa có cán bộ được gán vụ việc này.',
  rolePrimary: 'Phụ trách chính',
  roleSupporting: 'Hỗ trợ',
  unitLabel: 'Đơn vị',
  addStaff: 'Thêm nhân sự hỗ trợ',
  addStaffHint: 'Nhập UUID tài khoản nội bộ (ví dụ điều tra viên).',
  reassignPrimary: 'Đổi phụ trách chính',
  reassignSelect: 'Chọn cán bộ',
  reassignOrUuid: 'Hoặc UUID cán bộ',
  remove: 'Gỡ',
  successAdd: 'Đã thêm nhân sự hỗ trợ',
  successRemove: 'Đã gỡ nhân sự',
  successReassign: 'Đã đổi phụ trách chính',
  error: 'Thao tác thất bại. Thử lại.',
} as const;

function roleLabel(role: string): string {
  return role === 'PRIMARY' ? COPY.rolePrimary : COPY.roleSupporting;
}

function apiMessage(err: unknown): string {
  return apiErrorMessage(err, COPY.error);
}

export function CaseTeamPanel({
  caseId,
  detail,
  onUpdated,
  mutationsDisabled = false,
  lockToken = null,
}: {
  caseId: string;
  detail: InternalCaseDetail;
  onUpdated: () => void;
  mutationsDisabled?: boolean;
  lockToken?: string | null;
}) {
  const manageable = canManageCaseTeam(detail) && !mutationsDisabled;
  const staff = detail.caseStaff ?? [];
  const supporting = staff.filter((m) => m.assignmentRole === 'SUPPORTING');
  const primary = staff.find((m) => m.assignmentRole === 'PRIMARY');

  const [addUserId, setAddUserId] = useState('');
  const [reassignUserId, setReassignUserId] = useState('');
  const [reassignSelect, setReassignSelect] = useState('');
  const [busy, setBusy] = useState<'add' | 'reassign' | string | null>(null);
  const [conflictKind, setConflictKind] = useState<MutationConflictKind | null>(null);

  async function handleAddStaff() {
    const trimmed = addUserId.trim();
    if (!trimmed) return;
    setBusy('add');
    try {
      await addCaseStaff(caseId, trimmed);
      setAddUserId('');
      toast.success(COPY.successAdd);
      onUpdated();
    } catch (err) {
      toast.error(apiMessage(err));
    } finally {
      setBusy(null);
    }
  }

  async function handleRemove(userId: string) {
    setBusy(userId);
    try {
      await removeCaseStaff(caseId, userId);
      toast.success(COPY.successRemove);
      onUpdated();
    } catch (err) {
      toast.error(apiMessage(err));
    } finally {
      setBusy(null);
    }
  }

  async function handleReassign() {
    const targetId = reassignSelect || reassignUserId.trim();
    if (!targetId) return;
    setBusy('reassign');
    try {
      await assignPrimaryOfficer(caseId, {
        assignedOfficerId: targetId,
        version: detail.version,
        lockToken,
      });
      setReassignSelect('');
      setReassignUserId('');
      toast.success(COPY.successReassign);
      onUpdated();
    } catch (err) {
      const kind = classifyMutationError(err);
      if (kind) {
        setConflictKind(kind);
        return;
      }
      toast.error(apiMessage(err));
    } finally {
      setBusy(null);
    }
  }

  return (
    <>
    <section className="rounded-lg border border-border bg-card p-4">
      <SectionLabel>{COPY.title}</SectionLabel>

      {staff.length === 0 && !detail.handlingUnitName ? (
        <p className="text-sm text-warning">{COPY.empty}</p>
      ) : (
        <ul className="mb-3 space-y-2.5">
          {staff.map((member) => (
            <li key={member.userId} className="flex items-start justify-between gap-2">
              <div className="flex min-w-0 items-center gap-2">
                <UserAvatar name={member.username} size="sm" />
                <div className="min-w-0">
                  <p className="truncate text-[13px] font-semibold">{member.username}</p>
                  <p className="text-[11px] text-muted-foreground">
                    {roleLabel(member.assignmentRole)}
                  </p>
                </div>
              </div>
              {manageable && member.assignmentRole === 'SUPPORTING' && (
                <Button
                  type="button"
                  variant="ghost"
                  size="sm"
                  className="h-8 shrink-0 text-destructive hover:text-destructive"
                  disabled={busy === member.userId}
                  onClick={() => void handleRemove(member.userId)}
                >
                  {busy === member.userId ? (
                    <Loader2 className="h-3.5 w-3.5 animate-spin" />
                  ) : (
                    <>
                      <UserMinus className="mr-1 h-3.5 w-3.5" />
                      {COPY.remove}
                    </>
                  )}
                </Button>
              )}
            </li>
          ))}
        </ul>
      )}

      {detail.handlingUnitName && (
        <div className="mb-3 rounded-md bg-canvas px-2.5 py-1.5 text-xs text-ink-secondary">
          {COPY.unitLabel}: {detail.handlingUnitName}
        </div>
      )}

      {manageable && (
        <div className="space-y-4 border-t border-border pt-3">
          <div className="space-y-2">
            <Label className="text-xs font-medium">{COPY.addStaff}</Label>
            <p className="text-[11px] text-muted-foreground">{COPY.addStaffHint}</p>
            <div className="flex gap-2">
              <Input
                value={addUserId}
                onChange={(e) => setAddUserId(e.target.value)}
                placeholder="UUID cán bộ"
                className="h-9 text-xs"
              />
              <Button
                type="button"
                size="sm"
                className="h-9 shrink-0"
                disabled={busy === 'add' || !addUserId.trim()}
                onClick={() => void handleAddStaff()}
              >
                {busy === 'add' ? (
                  <Loader2 className="h-4 w-4 animate-spin" />
                ) : (
                  <>
                    <UserPlus className="mr-1 h-3.5 w-3.5" />
                    Thêm
                  </>
                )}
              </Button>
            </div>
          </div>

          {primary && (
            <div className="space-y-2">
              <Label className="text-xs font-medium">{COPY.reassignPrimary}</Label>
              {supporting.length > 0 && (
                <Select value={reassignSelect} onValueChange={setReassignSelect}>
                  <SelectTrigger className="h-9 text-xs">
                    <SelectValue placeholder={COPY.reassignSelect} />
                  </SelectTrigger>
                  <SelectContent>
                    {supporting.map((m) => (
                      <SelectItem key={m.userId} value={m.userId}>
                        {m.username}
                      </SelectItem>
                    ))}
                  </SelectContent>
                </Select>
              )}
              <Input
                value={reassignUserId}
                onChange={(e) => setReassignUserId(e.target.value)}
                placeholder={COPY.reassignOrUuid}
                className="h-9 text-xs"
              />
              <Button
                type="button"
                variant="outline"
                size="sm"
                className="w-full"
                disabled={
                  busy === 'reassign' || (!reassignSelect && !reassignUserId.trim())
                }
                onClick={() => void handleReassign()}
              >
                {busy === 'reassign' ? (
                  <Loader2 className="h-4 w-4 animate-spin" />
                ) : (
                  COPY.reassignPrimary
                )}
              </Button>
            </div>
          )}

          {!primary && (
            <div className="space-y-2">
              <Label className="text-xs font-medium">Gán phụ trách chính</Label>
              <Input
                value={reassignUserId}
                onChange={(e) => setReassignUserId(e.target.value)}
                placeholder="UUID cán bộ nội bộ"
                className="h-9 text-xs"
              />
              <Button
                type="button"
                variant="outline"
                size="sm"
                className="w-full"
                disabled={busy === 'reassign' || !reassignUserId.trim()}
                onClick={() => void handleReassign()}
              >
                {busy === 'reassign' ? (
                  <Loader2 className="h-4 w-4 animate-spin" />
                ) : (
                  'Gán phụ trách'
                )}
              </Button>
            </div>
          )}
        </div>
      )}
    </section>
    {conflictKind && (
      <VersionConflictDialog
        open={conflictKind !== null}
        kind={conflictKind}
        onOpenChange={(open) => {
          if (!open) setConflictKind(null);
        }}
        onRefresh={onUpdated}
      />
    )}
    </>
  );
}
