"use client"

import { useState } from "react"
import Link from "next/link"
import { useSearchParams } from "next/navigation"
import { format } from "date-fns"
import { Plus } from "lucide-react"

import { CategoryIcon } from "@/components/hisaab/category-icon"
import { ExpenseFilters } from "@/components/hisaab/expense-filters"
import { ExpenseSummary } from "@/components/hisaab/expense-summary"
import type { MemberLike } from "@/components/hisaab/member-avatar"
import { Money } from "@/components/hisaab/money"
import { SectionHeading } from "@/components/hisaab/section-heading"
import { Button } from "@/components/ui/button"
import {
  type ExpenseFilter,
  type FilterableExpense,
  expenseFilterQuery,
  filterExpenses,
  parseExpenseFilter,
  summarizeExpenses,
} from "@/lib/expense-filter"

/// How many rows the list opens with, and how many "Show more" adds.
const PAGE_SIZE = 50

export type ExpenseRow = FilterableExpense & {
  id: string
  currency: string
  amountMinor: number
  category: { id: string; key: string; label: string } | null
  commentCount: number
  myImpactMinor: number
  involvesMe: boolean
}

/// `day` is a calendar day, `yyyy-MM-dd`; building the date from its parts
/// keeps it the same day in every time zone.
function dayLabel(day: string, today: string) {
  const [year, month, date] = day.split("-").map(Number) as [
    number,
    number,
    number,
  ]
  const before = new Date(`${today}T00:00:00Z`)
  before.setUTCDate(before.getUTCDate() - 1)
  if (day === today) return "Today"
  if (day === before.toISOString().slice(0, 10)) return "Yesterday"
  return format(
    new Date(year, month - 1, date),
    day.slice(0, 4) === today.slice(0, 4) ? "EEEE, d MMMM" : "d MMMM yyyy"
  )
}

/// The ledger with its filters. The whole history is already here for the
/// totals, so filtering happens in the browser: it answers at once, works on a
/// bad connection, and never waits on a page load to show its result.
export function ExpenseBrowser({
  groupId,
  currency,
  viewerId,
  expenses,
  people,
  categories,
  balances,
  today,
}: {
  groupId: string
  currency: string
  viewerId: string
  expenses: ExpenseRow[]
  people: MemberLike[]
  categories: { id: string; label: string }[]
  /// Each person's net position in the whole group.
  balances: Record<string, number>
  today: string
}) {
  // The filter lives in the URL, so a filtered view can be shared or reloaded.
  const params = useSearchParams()
  const filter = parseExpenseFilter(Object.fromEntries(params))
  const apply = (next: ExpenseFilter) =>
    window.history.replaceState(
      null,
      "",
      `/groups/${groupId}${expenseFilterQuery(next)}`
    )

  const [limit, setLimit] = useState(PAGE_SIZE)
  const matching = filterExpenses(expenses, filter, viewerId)
  const visible = matching.slice(0, limit)
  const nameOf = new Map(people.map(({ userId, name }) => [userId, name]))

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
            name: nameOf.get(onlyId)?.split(" ")[0] ?? "Someone",
          } as const)

  // Grouped by day so a long ledger reads as a diary rather than a wall of rows.
  const days = new Map<string, ExpenseRow[]>()
  for (const expense of visible) {
    const day = expense.date.toISOString().slice(0, 10)
    const rows = days.get(day)
    if (rows) rows.push(expense)
    else days.set(day, [expense])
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
        currency={currency}
        count={matching.length}
        {...summarizeExpenses(matching, subjectIds)}
        netMinor={subjectIds.reduce((sum, id) => sum + (balances[id] ?? 0), 0)}
      />

      <ExpenseFilters
        filter={filter}
        onChange={apply}
        people={people}
        categories={categories}
        viewerId={viewerId}
      />

      {matching.length === 0 ? (
        <p className="rounded-2xl border border-dashed px-4 py-8 text-center text-sm text-muted-foreground">
          No expenses match these filters.
        </p>
      ) : null}

      {[...days.entries()].map(([day, rows]) => (
        <section key={day}>
          <SectionHeading>{dayLabel(day, today)}</SectionHeading>
          <ul className="divide-y overflow-hidden rounded-2xl border bg-card">
            {rows.map((expense, index) => (
              <li
                key={expense.id}
                style={{ "--stagger": index } as React.CSSProperties}
              >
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
                            : (nameOf.get(expense.payers[0]!.userId) ??
                              "Someone")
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
                            currency={currency}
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
        <Button
          variant="outline"
          className="w-full"
          onClick={() => setLimit(limit + PAGE_SIZE)}
        >
          Show more ({matching.length - visible.length} left)
        </Button>
      ) : null}
    </div>
  )
}
