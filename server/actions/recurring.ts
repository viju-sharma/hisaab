"use server"

import { revalidatePath } from "next/cache"
import { z } from "zod"

import { ActionError, defineAction } from "@/lib/action"
import { requireActiveGroupMember } from "@/lib/authz"
import { publishEvent } from "@/lib/events"
import { db } from "@/lib/db"
import type { JsonValue } from "@/lib/db-types"
import { fromDate, fromDateOrNull, now } from "@/lib/db-time"
import { newId } from "@/lib/id"
import { createOnce } from "@/lib/idempotent"
import { recordAudit } from "@/lib/observability/audit"
import { describeRecurrence, nextOccurrence } from "@/lib/recurrence"
import { recurringSchema } from "@/lib/validation"

const recurringIdSchema = z.object({ recurringId: z.string().min(1) })

export const createRecurring = defineAction(
  "recurring.create",
  recurringSchema,
  async (input, user) => {
    await requireActiveGroupMember(input.groupId)

    const rule = {
      frequency: input.frequency,
      interval: input.interval,
      anchorDay: input.anchorDay,
      weekday: input.weekday,
      endDate: input.endDate,
    }
    // Anchor one day before the start so the start date itself can be the first
    // occurrence rather than being skipped.
    const firstRun = nextOccurrence(
      rule,
      new Date(input.startDate.getTime() - 86_400_000)
    )
    if (!firstRun) {
      throw new ActionError("That schedule never comes round. Check the dates.")
    }

    const find = async (id: string) =>
      db.orm.public.RecurringExpense.where((entry) => entry.id.eq(id))
        .where((entry) => entry.createdById.eq(user.id))
        .where((entry) => entry.groupId.eq(input.groupId))
        .select("id")
        .first()

    const write = () =>
      db.transaction(async (tx) => {
        const timestamp = now()
        const created = await tx.orm.public.RecurringExpense.create({
          id: input.id ?? newId(),
          groupId: input.groupId,
          description: input.description,
          notes: input.notes || null,
          categoryId: input.categoryId,
          currency: input.currency,
          amountMinor: input.amountMinor,
          splitMethod: input.split.method,
          payerConfig: input.payers as unknown as JsonValue,
          splitConfig: input.split as unknown as JsonValue,
          frequency: input.frequency,
          interval: input.interval,
          anchorDay: input.anchorDay,
          weekday: input.weekday,
          startDate: fromDate(input.startDate),
          endDate: fromDateOrNull(input.endDate),
          nextRunAt: fromDate(firstRun),
          lastRunAt: null,
          isPaused: false,
          createdById: user.id,
          createdAt: timestamp,
          updatedAt: timestamp,
          deletedAt: null,
        })

        await recordAudit(tx, {
          action: "CREATE",
          entityType: "RecurringExpense",
          entityId: created.id,
          groupId: input.groupId,
          after: created,
        })
        await publishEvent(tx, {
          groupId: input.groupId,
          actorId: user.id,
          type: "RECURRING_CREATED",
          summary: `set up ${input.description} ${describeRecurrence(rule)}`,
          entityType: "RecurringExpense",
          entityId: created.id,
        })

        return { id: created.id }
      })

    const { row: recurring } = await createOnce(input.id, find, write)

    revalidatePath(`/groups/${input.groupId}/recurring`)
    return { recurringId: recurring.id }
  }
)

export const toggleRecurring = defineAction(
  "recurring.toggle",
  // Saying which state is wanted makes a retry harmless; without it a repeated
  // request would flip the schedule back.
  recurringIdSchema.extend({ paused: z.boolean().optional() }),
  async ({ recurringId, paused }, user) => {
    const recurring = await db.orm.public.RecurringExpense.where((entry) =>
      entry.id.eq(recurringId)
    ).first()
    if (!recurring) throw new ActionError("That schedule no longer exists.")
    await requireActiveGroupMember(recurring.groupId)
    if (recurring.deletedAt) throw new ActionError("That schedule was deleted.")
    const isPaused = paused ?? !recurring.isPaused
    if (isPaused === recurring.isPaused)
      return { recurringId, paused: isPaused }

    await db.transaction(async (tx) => {
      const updated = await tx.orm.public.RecurringExpense.where((entry) =>
        entry.id.eq(recurringId)
      ).update({ isPaused, updatedAt: now() })
      await recordAudit(tx, {
        action: "UPDATE",
        entityType: "RecurringExpense",
        entityId: recurringId,
        groupId: recurring.groupId,
        before: recurring,
        after: updated,
      })
      await publishEvent(tx, {
        groupId: recurring.groupId,
        actorId: user.id,
        type: "RECURRING_UPDATED",
        summary: `${updated?.isPaused ? "paused" : "resumed"} ${recurring.description}`,
        entityType: "RecurringExpense",
        entityId: recurringId,
      })
    })

    revalidatePath(`/groups/${recurring.groupId}/recurring`)
    return { recurringId, paused: isPaused }
  }
)

export const deleteRecurring = defineAction(
  "recurring.delete",
  recurringIdSchema,
  async ({ recurringId }, user) => {
    const recurring = await db.orm.public.RecurringExpense.where((entry) =>
      entry.id.eq(recurringId)
    ).first()
    if (!recurring) throw new ActionError("That schedule no longer exists.")
    await requireActiveGroupMember(recurring.groupId)

    await db.transaction(async (tx) => {
      const timestamp = now()
      const updated = await tx.orm.public.RecurringExpense.where((entry) =>
        entry.id.eq(recurringId)
      ).update({ deletedAt: timestamp, isPaused: true, updatedAt: timestamp })
      await recordAudit(tx, {
        action: "DELETE",
        entityType: "RecurringExpense",
        entityId: recurringId,
        groupId: recurring.groupId,
        before: recurring,
        after: updated,
      })
      await publishEvent(tx, {
        groupId: recurring.groupId,
        actorId: user.id,
        type: "RECURRING_UPDATED",
        summary: `removed the schedule for ${recurring.description}`,
        entityType: "RecurringExpense",
        entityId: recurringId,
      })
    })

    revalidatePath(`/groups/${recurring.groupId}/recurring`)
    return { groupId: recurring.groupId }
  }
)
