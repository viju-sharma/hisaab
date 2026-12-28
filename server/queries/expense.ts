import "server-only"

import { or } from "@prisma/orm-postgres/orm-client"

import { requireGroupMember } from "@/lib/authz"
import { db } from "@/lib/db"
import { fromExchangeRate } from "@/lib/db-decimal"
import { toDate } from "@/lib/db-time"

export type ExpenseListItem = Awaited<
  ReturnType<typeof listGroupExpenses>
>["expenses"][number]

/// Every live expense in the group, newest first. The whole history rather than
/// a page of it: the totals above the list are summed from these rows, and a
/// total over the latest thirty would be wrong. The balance maths already reads
/// the same rows on every visit.
export async function listGroupExpenses(groupId: string) {
  const { user } = await requireGroupMember(groupId)

  const rows = await db.orm.public.Expense.where((expense) =>
    expense.groupId.eq(groupId)
  )
    .where((expense) => expense.deletedAt.isNull())
    .select(
      "id",
      "description",
      "currency",
      "amountMinor",
      "groupAmountMinor",
      "date",
      "splitMethod"
    )
    .include("category", (category) =>
      category.select("id", "key", "label", "emoji")
    )
    .include("createdBy", (person) => person.select("id", "name", "imageUrl"))
    .include("payers", (payer) =>
      payer
        .select("userId", "groupAmountMinor")
        .include("user", (person) => person.select("name", "imageUrl"))
    )
    .include("splits", (split) => split.select("userId", "groupAmountMinor"))
    .include("comments", (comment) =>
      comment.where((entry) => entry.deletedAt.isNull()).count()
    )
    .orderBy([(expense) => expense.date.desc(), (expense) => expense.id.desc()])
    .all()

  return {
    expenses: rows.map((expense) => {
      const paid =
        expense.payers.find((payer) => payer.userId === user.id)
          ?.groupAmountMinor ?? 0
      const owed =
        expense.splits.find((split) => split.userId === user.id)
          ?.groupAmountMinor ?? 0
      return {
        id: expense.id,
        description: expense.description,
        currency: expense.currency,
        amountMinor: expense.amountMinor,
        groupAmountMinor: expense.groupAmountMinor,
        date: toDate(expense.date),
        splitMethod: expense.splitMethod,
        category: expense.category,
        createdBy: expense.createdBy,
        payers: expense.payers.map((payer) => ({
          userId: payer.userId,
          name: payer.user.name ?? "Someone",
          imageUrl: payer.user.imageUrl,
          amountMinor: payer.groupAmountMinor,
        })),
        splits: expense.splits.map((split) => ({
          userId: split.userId,
          amountMinor: split.groupAmountMinor,
        })),
        commentCount: expense.comments,
        /// The viewer's stake in this row: positive means they are up on it.
        myImpactMinor: paid - owed,
        involvesMe: paid !== 0 || owed !== 0,
      }
    }),
  }
}

export async function getExpenseDetail(expenseId: string) {
  const base = await db.orm.public.Expense.where((expense) =>
    expense.id.eq(expenseId)
  )
    .select("groupId", "deletedAt")
    .first()
  if (!base || base.deletedAt) return null

  const { user } = await requireGroupMember(base.groupId)

  const expense = await db.orm.public.Expense.where((entry) =>
    entry.id.eq(expenseId)
  )
    .select(
      "id",
      "groupId",
      "description",
      "notes",
      "currency",
      "amountMinor",
      "groupAmountMinor",
      "exchangeRate",
      "date",
      "splitMethod",
      "createdAt",
      "updatedAt"
    )
    .include("category", (category) =>
      category.select("id", "key", "label", "emoji")
    )
    .include("createdBy", (person) => person.select("id", "name", "imageUrl"))
    .include("group", (group) => group.select("id", "name", "currency"))
    .include("payers", (payer) =>
      payer
        .select("userId", "amountMinor")
        .include("user", (person) => person.select("name", "imageUrl"))
    )
    .include("splits", (split) =>
      split
        .select("userId", "amountMinor", "weight", "percentBp")
        .include("user", (person) => person.select("name", "imageUrl"))
    )
    .include("comments", (comment) =>
      comment
        .where((entry) => entry.deletedAt.isNull())
        .orderBy((entry) => entry.createdAt.asc())
        .select("id", "body", "createdAt")
        .include("user", (person) => person.select("id", "name", "imageUrl"))
    )
    .first()

  if (!expense) return null

  return {
    ...expense,
    exchangeRate: fromExchangeRate(expense.exchangeRate),
    date: toDate(expense.date),
    createdAt: toDate(expense.createdAt),
    updatedAt: toDate(expense.updatedAt),
    comments: expense.comments.map((comment) => ({
      ...comment,
      createdAt: toDate(comment.createdAt),
    })),
    viewerId: user.id,
  }
}

/// System categories plus anything the group has added.
export async function listCategories(groupId: string) {
  return db.orm.public.Category.where((category) =>
    or(category.groupId.isNull(), category.groupId.eq(groupId))
  )
    .orderBy([
      (category) => category.sortOrder.asc(),
      (category) => category.label.asc(),
    ])
    .select("id", "key", "label", "emoji")
    .all()
}
