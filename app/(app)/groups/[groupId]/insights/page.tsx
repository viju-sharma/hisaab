import { InsightsView } from "@/components/hisaab/insights-view"
import { listGroupExpenses } from "@/server/queries/expense"
import { getGroupDetail } from "@/server/queries/group"

export default async function GroupInsightsPage({
  params,
}: {
  params: Promise<{ groupId: string }>
}) {
  const { groupId } = await params
  const [{ expenses }, group] = await Promise.all([
    listGroupExpenses(groupId),
    getGroupDetail(groupId),
  ])

  if (expenses.length === 0) {
    return (
      <p className="rounded-2xl border border-dashed px-4 py-8 text-center text-sm text-muted-foreground">
        Add a few expenses to see where the money goes.
      </p>
    )
  }

  return (
    <InsightsView
      groupId={groupId}
      currency={group.currency}
      viewerId={group.viewer.userId}
      members={group.members.map(({ userId, name, imageUrl }) => ({
        userId,
        name,
        imageUrl,
      }))}
      expenses={expenses.map((expense) => ({
        description: "",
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
      }))}
      today={new Date().toISOString().slice(0, 10)}
    />
  )
}
