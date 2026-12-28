import Link from "next/link"
import { Plus } from "lucide-react"

import { ExpenseBrowser } from "@/components/hisaab/expense-browser"
import { Button } from "@/components/ui/button"
import {
  Empty,
  EmptyContent,
  EmptyDescription,
  EmptyHeader,
  EmptyTitle,
} from "@/components/ui/empty"
import { getGroupBalances } from "@/server/queries/balance"
import { listGroupExpenses } from "@/server/queries/expense"
import { getGroupDetail } from "@/server/queries/group"

export default async function GroupExpensesPage({
  params,
}: {
  params: Promise<{ groupId: string }>
}) {
  const { groupId } = await params
  const [{ expenses }, group, { balances }] = await Promise.all([
    listGroupExpenses(groupId),
    getGroupDetail(groupId),
    getGroupBalances(groupId),
  ])

  if (expenses.length === 0) {
    return (
      <Empty className="rounded-2xl border border-dashed">
        <EmptyHeader>
          <EmptyTitle>No expenses yet</EmptyTitle>
          <EmptyDescription>
            Add the first one — you can record something you paid, or something
            someone else did.
          </EmptyDescription>
        </EmptyHeader>
        <EmptyContent>
          <Button asChild size="sm">
            <Link href={`/groups/${groupId}/expenses/new`}>
              <Plus data-icon="inline-start" />
              Add an expense
            </Link>
          </Button>
        </EmptyContent>
      </Empty>
    )
  }

  const viewerId = group.viewer.userId
  // Someone who has left the group still paid for what they paid for, so they
  // stay selectable as long as an expense names them.
  const people = new Map(
    group.members.map(({ userId, name, imageUrl }) => [
      userId,
      { userId, name, imageUrl },
    ])
  )
  const categories = new Map<string, { id: string; label: string }>()
  for (const { payers, createdBy, category } of expenses) {
    const named = [
      ...payers,
      { ...createdBy, userId: createdBy.id, name: createdBy.name ?? "Someone" },
    ]
    for (const { userId, name, imageUrl } of named) {
      if (!people.has(userId)) people.set(userId, { userId, name, imageUrl })
    }
    if (category) {
      categories.set(category.id, { id: category.id, label: category.label })
    }
  }

  return (
    <ExpenseBrowser
      groupId={groupId}
      currency={group.currency}
      viewerId={viewerId}
      // Names travel once, in `people`, rather than on every row.
      expenses={expenses.map((expense) => ({
        id: expense.id,
        description: expense.description,
        currency: expense.currency,
        amountMinor: expense.amountMinor,
        groupAmountMinor: expense.groupAmountMinor,
        date: expense.date,
        category: expense.category && {
          id: expense.category.id,
          key: expense.category.key,
          label: expense.category.label,
        },
        createdBy: { id: expense.createdBy.id },
        payers: expense.payers.map(({ userId, amountMinor }) => ({
          userId,
          amountMinor,
        })),
        splits: expense.splits,
        commentCount: expense.commentCount,
        myImpactMinor: expense.myImpactMinor,
        involvesMe: expense.involvesMe,
      }))}
      people={[...people.values()]}
      categories={[...categories.values()].sort((a, b) =>
        a.label.localeCompare(b.label)
      )}
      balances={Object.fromEntries(
        balances.map((entry) => [entry.userId, entry.netMinor])
      )}
      today={new Date().toISOString().slice(0, 10)}
    />
  )
}
