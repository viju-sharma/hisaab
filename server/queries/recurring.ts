import "server-only"

import { requireGroupMember } from "@/lib/authz"
import { db } from "@/lib/db"
import { toDate } from "@/lib/db-time"
import { describeRecurrence } from "@/lib/recurrence"

export async function listGroupRecurring(groupId: string) {
  await requireGroupMember(groupId)

  const rows = await db.orm.public.RecurringExpense.where((template) =>
    template.groupId.eq(groupId)
  )
    .where((template) => template.deletedAt.isNull())
    .select(
      "id",
      "description",
      "currency",
      "amountMinor",
      "frequency",
      "interval",
      "anchorDay",
      "weekday",
      "nextRunAt",
      "isPaused"
    )
    .orderBy((template) => template.nextRunAt.asc())
    .all()

  return rows.map((row) => ({
    id: row.id,
    description: row.description,
    currency: row.currency,
    amountMinor: row.amountMinor,
    schedule: describeRecurrence(row),
    nextRunAt: toDate(row.nextRunAt),
    isPaused: row.isPaused,
  }))
}
