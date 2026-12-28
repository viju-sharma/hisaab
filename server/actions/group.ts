"use server"

import { revalidatePath } from "next/cache"
import { after } from "next/server"
import { or } from "@prisma/orm-postgres/orm-client"

import { ActionError, defineAction } from "@/lib/action"
import {
  requireActiveGroupMember,
  requireGroupAdmin,
  requireGroupMember,
  requireGroupOwner,
} from "@/lib/authz"
import { db } from "@/lib/db"
import { fromDate, now, toDateOrNull } from "@/lib/db-time"
import { publishEvent } from "@/lib/events"
import { newId } from "@/lib/id"
import { createOnce } from "@/lib/idempotent"
import {
  newInviteCode,
  newInviteToken,
  normaliseInviteCode,
} from "@/lib/invite"
import { recordAudit } from "@/lib/observability/audit"
import { sendPushToUsers } from "@/lib/push"
import {
  changeRoleSchema,
  createGroupSchema,
  createInviteSchema,
  groupIdSchema,
  joinGroupSchema,
  memberSchema,
  updateGroupSchema,
} from "@/lib/validation"

export const createGroup = defineAction(
  "group.create",
  createGroupSchema,
  async (input, user) => {
    const find = async (id: string) =>
      db.orm.public.Group.where((entry) => entry.id.eq(id))
        .where((entry) => entry.createdById.eq(user.id))
        .select("id")
        .first()

    const write = () =>
      db.transaction(async (tx) => {
        const timestamp = now()
        const groupId = input.id ?? newId()

        const created = await tx.orm.public.Group.create({
          id: groupId,
          name: input.name,
          description: input.description || null,
          type: input.type,
          colorKey: input.colorKey,
          currency: input.currency,
          simplifyDebts: input.simplifyDebts,
          createdById: user.id,
          createdAt: timestamp,
          updatedAt: timestamp,
          archivedAt: null,
          deletedAt: null,
        })

        await tx.orm.public.GroupMember.create({
          id: newId(),
          groupId,
          userId: user.id,
          role: "OWNER",
          nickname: null,
          joinedAt: timestamp,
          leftAt: null,
        })

        // Every group gets a shareable invite from the moment it exists, so
        // "create then share" is one step rather than two.
        await tx.orm.public.InviteCode.create({
          id: newId(),
          groupId,
          code: newInviteCode(),
          token: newInviteToken(),
          createdById: user.id,
          expiresAt: null,
          maxUses: null,
          useCount: 0,
          revokedAt: null,
          createdAt: timestamp,
        })

        await recordAudit(tx, {
          action: "CREATE",
          entityType: "Group",
          entityId: groupId,
          groupId,
          after: created,
        })
        await publishEvent(tx, {
          groupId,
          actorId: user.id,
          type: "GROUP_CREATED",
          summary: `created ${created.name}`,
          entityType: "Group",
          entityId: groupId,
        })

        return { id: created.id }
      })

    const { row: group } = await createOnce(input.id, find, write)

    revalidatePath("/groups")
    revalidatePath("/dashboard")
    return { groupId: group.id }
  }
)

export const updateGroup = defineAction(
  "group.update",
  updateGroupSchema,
  async ({ groupId, ...changes }, user) => {
    await requireGroupAdmin(groupId)

    await db.transaction(async (tx) => {
      const before = await tx.orm.public.Group.where((group) =>
        group.id.eq(groupId)
      ).first()
      if (!before) throw new ActionError("That group no longer exists.")

      const after_ = await tx.orm.public.Group.where((group) =>
        group.id.eq(groupId)
      ).update({
        ...changes,
        // Only touched when sent, so changing another setting keeps the note.
        ...(changes.description !== undefined && {
          description: changes.description || null,
        }),
        updatedAt: now(),
      })

      await recordAudit(tx, {
        action: "UPDATE",
        entityType: "Group",
        entityId: groupId,
        groupId,
        before,
        after: after_,
      })
      await publishEvent(tx, {
        groupId,
        actorId: user.id,
        type: "GROUP_UPDATED",
        summary: `updated the group settings`,
        entityType: "Group",
        entityId: groupId,
      })
    })

    revalidatePath(`/groups/${groupId}`)
    revalidatePath(`/groups/${groupId}/balances`)
    revalidatePath(`/groups/${groupId}/settings`)
    return { groupId }
  }
)

export const archiveGroup = defineAction(
  "group.archive",
  groupIdSchema,
  async ({ groupId }, user) => {
    await requireGroupOwner(groupId)

    await db.transaction(async (tx) => {
      const before = await tx.orm.public.Group.where((group) =>
        group.id.eq(groupId)
      ).first()
      if (!before) throw new ActionError("That group no longer exists.")
      if (before.archivedAt)
        throw new ActionError("This group is already archived.")

      const timestamp = now()
      const updated = await tx.orm.public.Group.where((group) =>
        group.id.eq(groupId)
      ).update({ archivedAt: timestamp, updatedAt: timestamp })

      await recordAudit(tx, {
        action: "UPDATE",
        entityType: "Group",
        entityId: groupId,
        groupId,
        before,
        after: updated,
      })
      await publishEvent(tx, {
        groupId,
        actorId: user.id,
        type: "GROUP_ARCHIVED",
        summary: `archived the group`,
        entityType: "Group",
        entityId: groupId,
      })
    })

    revalidatePath("/groups")
    return { groupId }
  }
)

export const unarchiveGroup = defineAction(
  "group.unarchive",
  groupIdSchema,
  async ({ groupId }, user) => {
    await requireGroupOwner(groupId)

    await db.transaction(async (tx) => {
      const before = await tx.orm.public.Group.where((group) =>
        group.id.eq(groupId)
      ).first()
      if (!before) throw new ActionError("That group no longer exists.")
      if (!before.archivedAt) return

      const updated = await tx.orm.public.Group.where((group) =>
        group.id.eq(groupId)
      ).update({ archivedAt: null, updatedAt: now() })

      await recordAudit(tx, {
        action: "RESTORE",
        entityType: "Group",
        entityId: groupId,
        groupId,
        before,
        after: updated,
      })
      await publishEvent(tx, {
        groupId,
        actorId: user.id,
        type: "GROUP_UPDATED",
        summary: "unarchived the group",
        entityType: "Group",
        entityId: groupId,
      })
    })

    revalidatePath("/groups")
    revalidatePath(`/groups/${groupId}`)
    return { groupId }
  }
)

/// Without this an owner could never leave: `leaveGroup` tells them to hand the
/// group over first. The old owner stays on as an admin.
export const transferOwnership = defineAction(
  "group.transfer",
  memberSchema,
  async ({ groupId, userId }, user) => {
    const { membership } = await requireGroupOwner(groupId)
    if (userId === user.id) throw new ActionError("You already own this group.")

    await db.transaction(async (tx) => {
      const target = await tx.orm.public.GroupMember.where({
        groupId,
        userId,
      }).first()
      if (!target || target.leftAt)
        throw new ActionError("They are not in this group.")

      const promoted = await tx.orm.public.GroupMember.where((member) =>
        member.id.eq(target.id)
      ).update({ role: "OWNER" })
      await tx.orm.public.GroupMember.where((member) =>
        member.id.eq(membership.id)
      ).update({ role: "ADMIN" })

      await recordAudit(tx, {
        action: "UPDATE",
        entityType: "GroupMember",
        entityId: target.id,
        groupId,
        before: target,
        after: promoted,
      })
      await publishEvent(tx, {
        groupId,
        actorId: user.id,
        type: "MEMBER_ROLE_CHANGED",
        summary: "handed over the group",
        entityType: "GroupMember",
        entityId: target.id,
        notify: {
          userIds: [userId],
          title: `${user.name ?? "Someone"} made you the group owner`,
          href: `/groups/${groupId}/settings`,
        },
      })
    })

    revalidatePath(`/groups/${groupId}`)
    return { groupId }
  }
)

const NUDGE_COOLDOWN_MS = 24 * 60 * 60 * 1000

/// A reminder one person chooses to send. Only to someone who really owes the
/// sender, and at most once a day, so it cannot be used to pester anybody.
export const remindMember = defineAction(
  "group.remind",
  memberSchema,
  async ({ groupId, userId }, user) => {
    await requireActiveGroupMember(groupId)

    const group = await db.orm.public.Group.where((entry) =>
      entry.id.eq(groupId)
    )
      .select("name", "currency", "simplifyDebts")
      .first()
    if (!group) throw new ActionError("That group no longer exists.")

    const { netBalances, pairwiseBalances, simplifyDebts } =
      await import("@/lib/balance")
    const ledger = await loadLedger(groupId)
    const transfers = group.simplifyDebts
      ? simplifyDebts(netBalances(ledger), pairwiseBalances(ledger))
      : pairwiseBalances(ledger)
    const debt = transfers.find(
      (entry) => entry.fromUserId === userId && entry.toUserId === user.id
    )
    if (!debt) throw new ActionError("They do not owe you anything here.")

    const recipient = await db.orm.public.User.where((entry) =>
      entry.id.eq(userId)
    )
      .select("remindersEnabled", "deletedAt")
      .first()
    if (!recipient || recipient.deletedAt || !recipient.remindersEnabled) {
      throw new ActionError("They have turned reminders off.")
    }

    const recent = await db.orm.public.Notification.where((entry) =>
      entry.userId.eq(userId)
    )
      .where((entry) => entry.groupId.eq(groupId))
      .where((entry) => entry.type.eq("PAYMENT_REMINDER"))
      .where((entry) =>
        entry.createdAt.gte(fromDate(new Date(Date.now() - NUDGE_COOLDOWN_MS)))
      )
      .select("id")
      .first()
    if (recent) {
      throw new ActionError("They were already reminded today.")
    }

    const { formatMoney } = await import("@/lib/money")
    const title = `${user.name ?? "Someone"} reminded you about ${formatMoney(debt.amountMinor, group.currency)}`
    const body = `In ${group.name}`
    const href = `/groups/${groupId}/balances`
    await db.orm.public.Notification.create({
      id: newId(),
      userId,
      groupId,
      type: "PAYMENT_REMINDER",
      title,
      body,
      href,
      entityType: null,
      entityId: null,
      data: null,
      readAt: null,
      createdAt: now(),
    })
    after(() =>
      sendPushToUsers([userId], {
        title,
        body,
        href,
        tag: `reminder-${groupId}`,
      })
    )
    return { userId }
  }
)

export const createInvite = defineAction(
  "invite.create",
  createInviteSchema,
  async ({ groupId, expiresInDays, maxUses }, user) => {
    await requireGroupAdmin(groupId)

    const invite = await db.transaction(async (tx) => {
      // A fresh invite retires the old one, so a link shared with the wrong
      // person stops working the moment a new one is generated.
      await tx.orm.public.InviteCode.where((entry) => entry.groupId.eq(groupId))
        .where((entry) => entry.revokedAt.isNull())
        .updateAll({ revokedAt: now() })

      const created = await tx.orm.public.InviteCode.create({
        id: newId(),
        groupId,
        code: newInviteCode(),
        token: newInviteToken(),
        createdById: user.id,
        maxUses: maxUses ?? null,
        useCount: 0,
        revokedAt: null,
        createdAt: now(),
        expiresAt: expiresInDays
          ? fromDate(new Date(Date.now() + expiresInDays * 86_400_000))
          : null,
      })

      await recordAudit(tx, {
        action: "INVITE",
        entityType: "InviteCode",
        entityId: created.id,
        groupId,
        after: {
          code: created.code,
          expiresAt: created.expiresAt,
          maxUses: maxUses ?? null,
        },
      })
      return created
    })

    revalidatePath(`/groups/${groupId}`)
    return { code: invite.code, token: invite.token }
  }
)

export const joinGroup = defineAction(
  "group.join",
  joinGroupSchema,
  async ({ code }, user) => {
    const normalised = normaliseInviteCode(code)
    const raw = code.trim().split("/").pop() ?? code.trim()

    const invite = await db.orm.public.InviteCode.where((entry) =>
      or(entry.token.eq(raw), entry.code.eq(normalised))
    )
      .include("group", (group) => group.select("id", "name", "deletedAt"))
      .first()

    if (!invite || invite.group.deletedAt) {
      throw new ActionError("That invite code doesn't match any group.")
    }
    if (invite.revokedAt) {
      throw new ActionError("That invite has been revoked. Ask for a new one.")
    }
    const expiresAt = toDateOrNull(invite.expiresAt)
    if (expiresAt && expiresAt < new Date()) {
      throw new ActionError("That invite has expired. Ask for a new one.")
    }
    if (invite.maxUses != null && invite.useCount >= invite.maxUses) {
      throw new ActionError("That invite has been used up. Ask for a new one.")
    }

    const groupId = invite.groupId

    const existing = await db.orm.public.GroupMember.where({
      groupId,
      userId: user.id,
    }).first()
    if (existing && !existing.leftAt) {
      return { groupId, alreadyMember: true }
    }

    const recipients = await db.transaction(async (tx) => {
      const membership = existing
        ? await tx.orm.public.GroupMember.where((member) =>
            member.id.eq(existing.id)
          ).update({ leftAt: null, joinedAt: now() })
        : await tx.orm.public.GroupMember.create({
            id: newId(),
            groupId,
            userId: user.id,
            role: "MEMBER",
            nickname: null,
            joinedAt: now(),
            leftAt: null,
          })
      if (!membership) throw new ActionError("Could not join that group.")

      // Read-modify-write would let two people joining at once share a use, so
      // the counter is bumped in the database.
      await tx.execute(
        db.raw
          .sql`UPDATE "public"."InviteCode" SET "useCount" = "useCount" + 1 WHERE "id" = ${invite.id}`
          .affectedCount()
          .build()
      )

      await recordAudit(tx, {
        action: "JOIN",
        entityType: "GroupMember",
        entityId: membership.id,
        groupId,
        after: membership,
      })

      const members = await tx.orm.public.GroupMember.where((member) =>
        member.groupId.eq(groupId)
      )
        .where((member) => member.leftAt.isNull())
        .select("userId")
        .all()

      return publishEvent(tx, {
        groupId,
        actorId: user.id,
        type: "MEMBER_JOINED",
        summary: `joined ${invite.group.name}`,
        entityType: "GroupMember",
        entityId: membership.id,
        notify: {
          userIds: members.map((member) => member.userId),
          title: `${user.name ?? "Someone"} joined ${invite.group.name}`,
          href: `/groups/${groupId}`,
        },
      })
    })

    after(() =>
      sendPushToUsers(recipients, {
        title: `${user.name ?? "Someone"} joined ${invite.group.name}`,
        href: `/groups/${groupId}`,
        tag: `group-${groupId}`,
      })
    )

    revalidatePath("/groups")
    return { groupId, alreadyMember: false }
  }
)

export const leaveGroup = defineAction(
  "group.leave",
  groupIdSchema,
  async ({ groupId }, user) => {
    const { membership } = await requireGroupMember(groupId)

    if (membership.role === "OWNER") {
      throw new ActionError(
        "Hand the group over to another member before leaving."
      )
    }

    // Leaving with an outstanding balance would strand the debt, so the ledger
    // has to be square first.
    const { netFor, netBalances } = await import("@/lib/balance")
    const ledger = await loadLedger(groupId)
    if (netFor(netBalances(ledger), user.id) !== 0) {
      throw new ActionError("Settle up before leaving this group.")
    }

    await db.transaction(async (tx) => {
      const updated = await tx.orm.public.GroupMember.where((member) =>
        member.id.eq(membership.id)
      ).update({ leftAt: now() })
      await recordAudit(tx, {
        action: "LEAVE",
        entityType: "GroupMember",
        entityId: membership.id,
        groupId,
        before: membership,
        after: updated,
      })
      await publishEvent(tx, {
        groupId,
        actorId: user.id,
        type: "MEMBER_LEFT",
        summary: "left the group",
        entityType: "GroupMember",
        entityId: membership.id,
      })
    })

    revalidatePath("/groups")
    return { groupId }
  }
)

export const removeMember = defineAction(
  "group.removeMember",
  memberSchema,
  async ({ groupId, userId }, user) => {
    await requireGroupAdmin(groupId)
    if (userId === user.id) throw new ActionError("Use 'Leave group' instead.")

    const target = await db.orm.public.GroupMember.where({
      groupId,
      userId,
    }).first()
    if (!target || target.leftAt)
      throw new ActionError("They are not in this group.")
    if (target.role === "OWNER")
      throw new ActionError("The owner cannot be removed.")

    const { netFor, netBalances } = await import("@/lib/balance")
    const ledger = await loadLedger(groupId)
    if (netFor(netBalances(ledger), userId) !== 0) {
      throw new ActionError("Settle their balance before removing them.")
    }

    await db.transaction(async (tx) => {
      const updated = await tx.orm.public.GroupMember.where((member) =>
        member.id.eq(target.id)
      ).update({ leftAt: now() })
      await recordAudit(tx, {
        action: "LEAVE",
        entityType: "GroupMember",
        entityId: target.id,
        groupId,
        before: target,
        after: updated,
      })
      await publishEvent(tx, {
        groupId,
        actorId: user.id,
        type: "MEMBER_LEFT",
        summary: "removed a member",
        entityType: "GroupMember",
        entityId: target.id,
      })
    })

    revalidatePath(`/groups/${groupId}`)
    return { groupId }
  }
)

export const changeMemberRole = defineAction(
  "group.changeRole",
  changeRoleSchema,
  async ({ groupId, userId, role }, user) => {
    await requireGroupOwner(groupId)
    if (userId === user.id)
      throw new ActionError("You cannot change your own role.")

    await db.transaction(async (tx) => {
      const before = await tx.orm.public.GroupMember.where({
        groupId,
        userId,
      }).first()
      if (!before) throw new ActionError("They are not in this group.")

      const updated = await tx.orm.public.GroupMember.where((member) =>
        member.id.eq(before.id)
      ).update({ role })
      await recordAudit(tx, {
        action: "UPDATE",
        entityType: "GroupMember",
        entityId: before.id,
        groupId,
        before,
        after: updated,
      })
      await publishEvent(tx, {
        groupId,
        actorId: user.id,
        type: "MEMBER_ROLE_CHANGED",
        summary: `made a member ${role.toLowerCase()}`,
        entityType: "GroupMember",
        entityId: before.id,
      })
    })

    revalidatePath(`/groups/${groupId}`)
    return { groupId }
  }
)

/// Minimal ledger read used by the guards above. The full read path lives in
/// server/queries/balance.ts; this stays here to avoid a circular import.
async function loadLedger(groupId: string) {
  const [expenses, settlements] = await Promise.all([
    db.orm.public.Expense.where((expense) => expense.groupId.eq(groupId))
      .where((expense) => expense.deletedAt.isNull())
      .select("id")
      .include("payers", (payer) => payer.select("userId", "groupAmountMinor"))
      .include("splits", (split) => split.select("userId", "groupAmountMinor"))
      .all(),
    db.orm.public.Settlement.where((entry) => entry.groupId.eq(groupId))
      .where((entry) => entry.deletedAt.isNull())
      .select("fromUserId", "toUserId", "groupAmountMinor")
      .all(),
  ])

  return {
    expenses: expenses.map((expense) => ({
      payers: expense.payers.map((payer) => ({
        userId: payer.userId,
        amountMinor: payer.groupAmountMinor,
      })),
      splits: expense.splits.map((split) => ({
        userId: split.userId,
        amountMinor: split.groupAmountMinor,
      })),
    })),
    settlements: settlements.map((entry) => ({
      fromUserId: entry.fromUserId,
      toUserId: entry.toUserId,
      amountMinor: entry.groupAmountMinor,
    })),
  }
}
