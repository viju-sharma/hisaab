import "server-only"

import { requireGroupMember } from "@/lib/authz"
import { db } from "@/lib/db"
import { toDate } from "@/lib/db-time"

/// Recorded payments, newest first, in both the currency they were made in and
/// the group's.
export async function listGroupSettlements(groupId: string) {
  await requireGroupMember(groupId)

  const rows = await db.orm.public.Settlement.where((entry) =>
    entry.groupId.eq(groupId)
  )
    .where((entry) => entry.deletedAt.isNull())
    .select(
      "id",
      "fromUserId",
      "toUserId",
      "currency",
      "amountMinor",
      "groupAmountMinor",
      "method",
      "date",
      "note"
    )
    .include("fromUser", (person) => person.select("name", "imageUrl"))
    .include("toUser", (person) => person.select("name", "imageUrl"))
    .orderBy([(entry) => entry.date.desc(), (entry) => entry.id.desc()])
    .all()

  return rows.map(({ fromUser, toUser, ...row }) => ({
    ...row,
    date: toDate(row.date),
    fromName: fromUser.name ?? "Someone",
    toName: toUser.name ?? "Someone",
    fromImageUrl: fromUser.imageUrl,
    toImageUrl: toUser.imageUrl,
  }))
}
