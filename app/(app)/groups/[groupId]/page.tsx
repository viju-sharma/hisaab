import Link from "next/link"
import { format, isThisYear, isToday, isYesterday } from "date-fns"
import { Plus } from "lucide-react"

import { CategoryIcon } from "@/components/hisaab/category-icon"
import { ExpenseFilters } from "@/components/hisaab/expense-filters"
import { ExpenseSummary } from "@/components/hisaab/expense-summary"
import { Money } from "@/components/hisaab/money"
import { Button } from "@/components/ui/button"
import { SectionHeading } from "@/components/hisaab/section-heading"
import {
  Empty,
  EmptyContent,
  EmptyDescription,
  EmptyHeader,
  EmptyTitle,
} from "@/components/ui/empty"
import { netFor } from "@/lib/balance"
import {
  expenseFilterQuery,
  filterExpenses,
  parseExpenseFilter,
  summarizeExpenses,
} from "@/lib/expense-filter"
import { getGroupBalances } from "@/server/queries/balance"
import { listGroupExpenses } from "@/server/queries/expense"
import { getGroupDetail } from "@/server/queries/group"

/// How many rows the list opens with, and how many "Show more" adds.
const PAGE_SIZE = 50

function dayLabel(date: Date) {
  if (isToday(date)) return "Today"
  if (isYesterday(date)) return "Yesterday"
  return format(date, isThisYear(date) ? "EEEE, d MMMM" : "d MMMM yyyy")
}

export default async function GroupExpensesPage({
  params,
  searchParams,
}: {
  params: Promise<{ groupId: string }>
  searchParams: Promise<Record<string, string | string[] | undefined>>
}) {
  const { groupId } = await params
  const query = await searchParams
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
  const filter = parseExpenseFilter(query)
  const matching = filterExpenses(expenses, filter)
  const limit = Math.max(PAGE_SIZE, Number(query.show) || 0)
  const visible = matching.slice(0, limit)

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

  // With nobody picked, the figures are the viewer's own.
  const subjectIds = filter.paidBy.length > 0 ? filter.paidBy : [viewerId]
  const onlyId = subjectIds.length === 1 ? subjectIds[0]! : null
  const subject =
    onlyId === null
      ? ({ kind: "many" } as const)
      : onlyId === viewerId
        ? ({ kind: "you" } as const)
        : ({
            kind: "one",
            name: people.get(onlyId)?.name.split(" ")[0] ?? "Someone",
          } as const)

  // Grouped by day so a long ledger reads as a diary rather than a wall of rows.
  const days = new Map<string, typeof expenses>()
  for (const expense of visible) {
    const key = dayLabel(expense.date)
    days.set(key, [...(days.get(key) ?? []), expense])
  }

  return (
    <div className="space-y-6">
      <div className="hidden justify-end md:flex">
        <Button asChild size="sm">
          <Link href={`/groups/${groupId}/expenses/new`}>
            <Plus data-icon="inline-start" />
            Add an expense
          </Link>
        </Button>
      </div>

      <ExpenseSummary
        subject={subject}
        currency={group.currency}
        count={matching.length}
        {...summarizeExpenses(matching, subjectIds)}
        netMinor={subjectIds.reduce((sum, id) => sum + netFor(balances, id), 0)}
      />

      <ExpenseFilters
        filter={filter}
        people={[...people.values()]}
        categories={[...categories.values()].sort((a, b) =>
          a.label.localeCompare(b.label)
        )}
        viewerId={viewerId}
      />

      {matching.length === 0 ? (
        <p className="rounded-2xl border border-dashed px-4 py-8 text-center text-sm text-muted-foreground">
          No expenses match these filters.
        </p>
      ) : null}

      {[...days.entries()].map(([day, rows]) => (
        <section key={day}>
          <SectionHeading>{day}</SectionHeading>
          <ul className="divide-y overflow-hidden rounded-2xl border bg-card">
            {rows.map((expense, index) => (
              <li key={expense.id} style={{ "--stagger": index } as React.CSSProperties}>
                <Link
                  href={`/groups/${groupId}/expenses/${expense.id}`}
                  className="animate-row-in flex items-center gap-3 px-4 py-3 transition-colors hover:bg-muted/60"
                >
                  <span className="flex size-9 shrink-0 items-center justify-center rounded-[0.2rem] border bg-background text-muted-foreground">
                    <CategoryIcon categoryKey={expense.category?.key} />
                  </span>

                  <span className="min-w-0 flex-1">
                    <span className="block truncate text-sm font-medium">
                      {expense.description}
                    </span>
                    {/* Only the name gives way when space is short: the amount
                        is what people scan for. */}
                    <span className="flex gap-1 text-xs whitespace-nowrap text-muted-foreground">
                      <span className="min-w-0 truncate">
                        {expense.payers.length === 1
                          ? expense.payers[0]!.userId === viewerId
                            ? "You"
                            : expense.payers[0]!.name
                          : `${expense.payers.length} people`}
                      </span>
                      <span className="shrink-0">
                        paid{" "}
                        <Money
                          minor={expense.amountMinor}
                          currency={expense.currency}
                        />
                      </span>
                      {expense.commentCount > 0 ? (
                        <span className="hidden shrink-0 sm:inline">
                          · {expense.commentCount} comment
                          {expense.commentCount === 1 ? "" : "s"}
                        </span>
                      ) : null}
                    </span>
                  </span>

                  <span className="shrink-0 text-right">
                    {expense.involvesMe ? (
                      <>
                        <span
                          data-slot="money"
                          className={
                            expense.myImpactMinor >= 0
                              ? "tabular block text-sm font-medium text-positive"
                              : "tabular block text-sm font-medium text-negative"
                          }
                        >
                          <Money
                            minor={Math.abs(expense.myImpactMinor)}
                            currency={group.currency}
                          />
                        </span>
                        <span className="text-[0.6875rem] text-muted-foreground">
                          {expense.myImpactMinor >= 0 ? "you lent" : "you owe"}
                        </span>
                      </>
                    ) : (
                      <span className="text-xs text-muted-foreground">
                        not involved
                      </span>
                    )}
                  </span>
                </Link>
              </li>
            ))}
          </ul>
        </section>
      ))}

      {matching.length > visible.length ? (
        <Button asChild variant="outline" className="w-full">
          <Link
            href={`/groups/${groupId}${expenseFilterQuery(filter, {
              show: String(limit + PAGE_SIZE),
            })}`}
            replace
            scroll={false}
          >
            Show more ({matching.length - visible.length} left)
          </Link>
        </Button>
      ) : null}
    </div>
  )
}
