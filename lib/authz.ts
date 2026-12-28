import { ActionError } from "@/lib/action"
import { ForbiddenError, getOrCreateUser } from "@/lib/auth"
import { db } from "@/lib/db"
import type { GroupMemberRow, MemberRole, UserRow } from "@/lib/db-types"

const RANK: Record<MemberRole, number> = { MEMBER: 0, ADMIN: 1, OWNER: 2 }

export type GroupAccess = {
  user: UserRow
  membership: GroupMemberRow
}

/// The real authorisation boundary. Next's proxy runs before rendering and the
/// docs are explicit that it is not an authorisation mechanism, so every
/// group-scoped read and write goes through here instead.
export async function requireGroupMember(
  groupId: string,
  minimumRole: MemberRole = "MEMBER"
): Promise<GroupAccess> {
  const user = await getOrCreateUser()

  const membership = await db.orm.public.GroupMember.where({
    groupId,
    userId: user.id,
  }).first()

  if (!membership || membership.leftAt) {
    throw new ForbiddenError("You are not a member of this group.")
  }
  if (RANK[membership.role] < RANK[minimumRole]) {
    throw new ForbiddenError(
      minimumRole === "OWNER"
        ? "Only the group owner can do that."
        : "Only group admins can do that."
    )
  }

  return { user, membership }
}

export function requireGroupAdmin(groupId: string) {
  return requireGroupMember(groupId, "ADMIN")
}

export function requireGroupOwner(groupId: string) {
  return requireGroupMember(groupId, "OWNER")
}

/// For anything that changes the ledger. Archiving promises that a group is
/// read-only, so that promise is kept here rather than by hiding buttons.
export async function requireActiveGroupMember(
  groupId: string
): Promise<GroupAccess> {
  const access = await requireGroupMember(groupId)
  const group = await db.orm.public.Group.where((entry) => entry.id.eq(groupId))
    .select("archivedAt", "deletedAt")
    .first()
  if (!group || group.deletedAt) {
    throw new ActionError("That group no longer exists.")
  }
  if (group.archivedAt) {
    throw new ActionError(
      "This group is archived. Unarchive it to make changes."
    )
  }
  return access
}
