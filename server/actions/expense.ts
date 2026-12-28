"use server"

import { revalidatePath } from "next/cache"
import { after } from "next/server"

import { ActionError, defineAction } from "@/lib/action"
import { requireActiveGroupMember, requireGroupMember } from "@/lib/authz"
import { db } from "@/lib/db"
import { toExchangeRate } from "@/lib/db-decimal"
import { fromDate, now, toDate } from "@/lib/db-time"
import { publishEvent } from "@/lib/events"
import { newId } from "@/lib/id"
import { createOnce } from "@/lib/idempotent"
import { formatMoney } from "@/lib/money"
import { recordAudit } from "@/lib/observability/audit"
import { sendPushToUsers } from "@/lib/push"
import {
  commentSchema,
  createExpenseSchema,
  expenseIdSchema,
  updateExpenseSchema,
} from "@/lib/validation"
import { buildExpense } from "@/server/services/expense"

export const createExpense = defineAction(
  "expense.create",
  createExpenseSchema,
  async (input, user) => {
    await requireActiveGroupMember(input.groupId)

    const group = await db.orm.public.Group.where((entry) =>
      entry.id.eq(input.groupId)
    )
      .select("id", "name", "currency")
      .first()
    if (!group) throw new ActionError("That group no longer exists.")

    const built = await buildExpense(input, group.currency)

    const find = async (id: string) => {
      const row = await db.orm.public.Expense.where((entry) => entry.id.eq(id))
        .where((entry) => entry.createdById.eq(user.id))
        .where((entry) => entry.groupId.eq(input.groupId))
        .select("id")
        .first()
      return row ? { expenseId: row.id, recipients: [] as string[] } : null
    }

    const write = () =>
      db.transaction(async (tx) => {
        const timestamp = now()
        const expenseId = input.id ?? newId()

        // Prisma 8 has no nested-create surface for the line tables, so the
        // parent and its lines are written as separate statements inside the one
        // transaction — the atomicity the nested form gave is unchanged.
        const created = await tx.orm.public.Expense.create({
          id: expenseId,
          groupId: input.groupId,
          description: input.description,
          notes: input.notes || null,
          categoryId: input.categoryId,
          currency: input.currency,
          amountMinor: input.amountMinor,
          exchangeRate: toExchangeRate(input.exchangeRate),
          groupAmountMinor: built.groupAmountMinor,
          date: fromDate(input.date),
          splitMethod: input.split.method,
          createdById: user.id,
          recurringExpenseId: null,
          receiptUrl: null,
          createdAt: timestamp,
          updatedAt: timestamp,
          deletedAt: null,
        })

        const payers = await tx.orm.public.ExpensePayer.createAll(
          built.payers.map((payer) => ({ id: newId(), expenseId, ...payer }))
        )
        const splits = await tx.orm.public.ExpenseSplit.createAll(
          built.splits.map((split) => ({
            id: newId(),
            expenseId,
            userId: split.userId,
            amountMinor: split.amountMinor,
            groupAmountMinor: split.groupAmountMinor,
            weight: split.weight ?? null,
            percentBp: split.percentBp ?? null,
          }))
        )

        await recordAudit(tx, {
          action: "CREATE",
          entityType: "Expense",
          entityId: expenseId,
          groupId: input.groupId,
          after: { ...created, payers, splits },
        })

        const amount = formatMoney(input.amountMinor, input.currency)
        const notified = await publishEvent(tx, {
          groupId: input.groupId,
          actorId: user.id,
          type: "EXPENSE_ADDED",
          summary: `added ${input.description} for ${amount}`,
          entityType: "Expense",
          entityId: expenseId,
          data: { amountMinor: input.amountMinor, currency: input.currency },
          notify: {
            // Everyone who owes a share of it, not the whole group.
            userIds: built.splits.map((split) => split.userId),
            title: `${user.name ?? "Someone"} added ${input.description}`,
            body: `${amount} in ${group.name}`,
            href: `/groups/${input.groupId}/expenses/${expenseId}`,
          },
        })

        return { expenseId, recipients: notified }
      })

    const { row, repeated } = await createOnce(input.id, find, write)
    if (repeated) return { expenseId: row.expenseId }

    after(() =>
      sendPushToUsers(row.recipients, {
        title: `${user.name ?? "Someone"} added ${input.description}`,
        body: `${formatMoney(input.amountMinor, input.currency)} in ${group.name}`,
        href: `/groups/${input.groupId}/expenses/${row.expenseId}`,
        tag: `expense-${row.expenseId}`,
      })
    )

    revalidatePath(`/groups/${input.groupId}`)
    revalidatePath("/dashboard")
    return { expenseId: row.expenseId }
  }
)

export const updateExpense = defineAction(
  "expense.update",
  updateExpenseSchema,
  async ({ expenseId, expectedUpdatedAt, ...input }, user) => {
    await requireActiveGroupMember(input.groupId)

    const group = await db.orm.public.Group.where((entry) =>
      entry.id.eq(input.groupId)
    )
      .select("name", "currency")
      .first()
    if (!group) throw new ActionError("That group no longer exists.")

    const built = await buildExpense(input, group.currency)

    const recipients = await db.transaction(async (tx) => {
      const before = await tx.orm.public.Expense.where((expense) =>
        expense.id.eq(expenseId)
      )
        .include("payers", (payer) => payer.select("userId", "amountMinor"))
        .include("splits", (split) => split.select("userId", "amountMinor"))
        .first()
      if (!before) throw new ActionError("That expense no longer exists.")
      if (before.groupId !== input.groupId) {
        throw new ActionError("That expense belongs to another group.")
      }
      if (before.deletedAt) throw new ActionError("That expense was deleted.")
      if (
        expectedUpdatedAt &&
        toDate(before.updatedAt).getTime() !== expectedUpdatedAt.getTime()
      ) {
        throw new ActionError(
          "Someone else changed this expense. Reload it before saving.",
          "conflict"
        )
      }

      // Lines are replaced wholesale: an edit can change who is involved, and
      // reconciling row by row would leave orphans.
      await tx.orm.public.ExpensePayer.where((payer) =>
        payer.expenseId.eq(expenseId)
      ).deleteAndCount()
      await tx.orm.public.ExpenseSplit.where((split) =>
        split.expenseId.eq(expenseId)
      ).deleteAndCount()

      const updated = await tx.orm.public.Expense.where((expense) =>
        expense.id.eq(expenseId)
      ).update({
        description: input.description,
        notes: input.notes || null,
        categoryId: input.categoryId,
        currency: input.currency,
        amountMinor: input.amountMinor,
        exchangeRate: toExchangeRate(input.exchangeRate),
        groupAmountMinor: built.groupAmountMinor,
        date: fromDate(input.date),
        splitMethod: input.split.method,
        updatedAt: now(),
      })

      const payers = await tx.orm.public.ExpensePayer.createAll(
        built.payers.map((payer) => ({ id: newId(), expenseId, ...payer }))
      )
      const splits = await tx.orm.public.ExpenseSplit.createAll(
        built.splits.map((split) => ({
          id: newId(),
          expenseId,
          userId: split.userId,
          amountMinor: split.amountMinor,
          groupAmountMinor: split.groupAmountMinor,
          weight: split.weight ?? null,
          percentBp: split.percentBp ?? null,
        }))
      )

      await recordAudit(tx, {
        action: "UPDATE",
        entityType: "Expense",
        entityId: expenseId,
        groupId: input.groupId,
        before,
        after: { ...updated, payers, splits },
      })
      return publishEvent(tx, {
        groupId: input.groupId,
        actorId: user.id,
        type: "EXPENSE_UPDATED",
        summary: `updated ${input.description}`,
        entityType: "Expense",
        entityId: expenseId,
        notify: {
          userIds: built.splits.map((split) => split.userId),
          title: `${user.name ?? "Someone"} updated ${input.description}`,
          href: `/groups/${input.groupId}/expenses/${expenseId}`,
        },
      })
    })

    after(() =>
      sendPushToUsers(recipients, {
        title: `${user.name ?? "Someone"} updated ${input.description}`,
        body: `Now ${formatMoney(input.amountMinor, input.currency)} in ${group.name}`,
        href: `/groups/${input.groupId}/expenses/${expenseId}`,
        tag: `expense-${expenseId}`,
      })
    )

    revalidatePath(`/groups/${input.groupId}`)
    revalidatePath("/dashboard")
    return { expenseId }
  }
)

export const deleteExpense = defineAction(
  "expense.delete",
  expenseIdSchema,
  async ({ expenseId }, user) => {
    const expense = await db.orm.public.Expense.where((entry) =>
      entry.id.eq(expenseId)
    )
      .include("splits", (split) => split.select("userId"))
      .first()
    if (!expense) throw new ActionError("That expense no longer exists.")

    await requireActiveGroupMember(expense.groupId)
    if (expense.deletedAt)
      throw new ActionError("That expense is already deleted.")

    const recipients = await db.transaction(async (tx) => {
      const timestamp = now()
      const updated = await tx.orm.public.Expense.where((entry) =>
        entry.id.eq(expenseId)
      ).update({ deletedAt: timestamp, updatedAt: timestamp })

      await recordAudit(tx, {
        action: "DELETE",
        entityType: "Expense",
        entityId: expenseId,
        groupId: expense.groupId,
        before: expense,
        after: updated,
      })
      return publishEvent(tx, {
        groupId: expense.groupId,
        actorId: user.id,
        type: "EXPENSE_DELETED",
        summary: `deleted ${expense.description}`,
        entityType: "Expense",
        entityId: expenseId,
        notify: {
          userIds: expense.splits.map((split) => split.userId),
          title: `${user.name ?? "Someone"} deleted ${expense.description}`,
          href: `/groups/${expense.groupId}`,
        },
      })
    })

    after(() =>
      sendPushToUsers(recipients, {
        title: `${user.name ?? "Someone"} deleted ${expense.description}`,
        body: formatMoney(expense.amountMinor, expense.currency),
        href: `/groups/${expense.groupId}`,
        tag: `expense-${expenseId}`,
      })
    )

    revalidatePath(`/groups/${expense.groupId}`)
    revalidatePath("/dashboard")
    return { groupId: expense.groupId }
  }
)

/// Puts a deleted expense back exactly as it was. Its payers and splits are
/// never removed by a delete, so nothing has to be reconstructed.
export const restoreExpense = defineAction(
  "expense.restore",
  expenseIdSchema,
  async ({ expenseId }, user) => {
    const expense = await db.orm.public.Expense.where((entry) =>
      entry.id.eq(expenseId)
    )
      .include("splits", (split) => split.select("userId"))
      .first()
    if (!expense) throw new ActionError("That expense no longer exists.")

    await requireActiveGroupMember(expense.groupId)
    // Already live: a repeated undo has nothing left to do.
    if (!expense.deletedAt) return { expenseId, groupId: expense.groupId }

    await db.transaction(async (tx) => {
      const updated = await tx.orm.public.Expense.where((entry) =>
        entry.id.eq(expenseId)
      ).update({ deletedAt: null, updatedAt: now() })

      await recordAudit(tx, {
        action: "RESTORE",
        entityType: "Expense",
        entityId: expenseId,
        groupId: expense.groupId,
        before: expense,
        after: updated,
      })
      await publishEvent(tx, {
        groupId: expense.groupId,
        actorId: user.id,
        type: "EXPENSE_UPDATED",
        summary: `restored ${expense.description}`,
        entityType: "Expense",
        entityId: expenseId,
        notify: {
          userIds: expense.splits.map((split) => split.userId),
          title: `${user.name ?? "Someone"} restored ${expense.description}`,
          href: `/groups/${expense.groupId}/expenses/${expenseId}`,
        },
      })
    })

    revalidatePath(`/groups/${expense.groupId}`)
    revalidatePath("/dashboard")
    return { expenseId, groupId: expense.groupId }
  }
)

export const addComment = defineAction(
  "expense.comment",
  commentSchema,
  async ({ id, expenseId, body }, user) => {
    const expense = await db.orm.public.Expense.where((entry) =>
      entry.id.eq(expenseId)
    )
      .select("groupId", "description", "deletedAt")
      .include("splits", (split) => split.select("userId"))
      .first()
    if (!expense || expense.deletedAt)
      throw new ActionError("That expense no longer exists.")

    await requireGroupMember(expense.groupId)

    const find = async (commentId: string) => {
      const row = await db.orm.public.Comment.where((entry) =>
        entry.id.eq(commentId)
      )
        .where((entry) => entry.userId.eq(user.id))
        .where((entry) => entry.expenseId.eq(expenseId))
        .select("id")
        .first()
      return row ? { commentId: row.id, recipients: [] as string[] } : null
    }

    const write = () =>
      db.transaction(async (tx) => {
        const timestamp = now()
        const created = await tx.orm.public.Comment.create({
          id: id ?? newId(),
          expenseId,
          userId: user.id,
          body,
          createdAt: timestamp,
          updatedAt: timestamp,
          deletedAt: null,
        })
        await recordAudit(tx, {
          action: "CREATE",
          entityType: "Comment",
          entityId: created.id,
          groupId: expense.groupId,
          after: created,
        })
        const recipients = await publishEvent(tx, {
          groupId: expense.groupId,
          actorId: user.id,
          type: "COMMENT_ADDED",
          summary: `commented on ${expense.description}`,
          entityType: "Expense",
          entityId: expenseId,
          notify: {
            userIds: expense.splits.map((split) => split.userId),
            title: `${user.name ?? "Someone"} commented on ${expense.description}`,
            body,
            href: `/groups/${expense.groupId}/expenses/${expenseId}`,
          },
        })
        return { commentId: created.id, recipients }
      })

    const { row, repeated } = await createOnce(id, find, write)
    if (repeated) return { commentId: row.commentId }

    after(() =>
      sendPushToUsers(row.recipients, {
        title: `${user.name ?? "Someone"} commented on ${expense.description}`,
        body,
        href: `/groups/${expense.groupId}/expenses/${expenseId}`,
        tag: `comments-${expenseId}`,
      })
    )

    revalidatePath(`/groups/${expense.groupId}/expenses/${expenseId}`)
    return { commentId: row.commentId }
  }
)
