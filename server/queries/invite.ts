import "server-only"

import { or } from "@prisma/orm-postgres/orm-client"

import { getOrCreateUser } from "@/lib/auth"
import { db } from "@/lib/db"
import { toDateOrNull } from "@/lib/db-time"
import { normaliseInviteCode } from "@/lib/invite"

/// What someone sees before joining: which group, and how many people. Names
/// and balances stay private until they are in.
export async function previewInvite(code: string) {
  const user = await getOrCreateUser()
  const raw = code.trim().split("/").pop() ?? code.trim()

  const invite = await db.orm.public.InviteCode.where((entry) =>
    or(entry.token.eq(raw), entry.code.eq(normaliseInviteCode(code)))
  )
    .include("group", (group) =>
      group.select("id", "name", "colorKey", "deletedAt")
    )
    .first()

  if (!invite || invite.group.deletedAt) return null
  const expiresAt = toDateOrNull(invite.expiresAt)
  const usable =
    !invite.revokedAt &&
    !(expiresAt && expiresAt < new Date()) &&
    !(invite.maxUses != null && invite.useCount >= invite.maxUses)

  const members = await db.orm.public.GroupMember.where((member) =>
    member.groupId.eq(invite.groupId)
  )
    .where((member) => member.leftAt.isNull())
    .select("userId")
    .all()

  return {
    groupId: invite.groupId,
    groupName: invite.group.name,
    colorKey: invite.group.colorKey,
    memberCount: members.length,
    alreadyMember: members.some((member) => member.userId === user.id),
    usable,
  }
}
