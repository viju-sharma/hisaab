"use client"

import { useState } from "react"
import { format } from "date-fns"

import type { ExpenseRow } from "@/components/hisaab/expense-browser"
import {
  MemberAvatar,
  type MemberLike,
} from "@/components/hisaab/member-avatar"
import { Money } from "@/components/hisaab/money"
import { PeriodPicker } from "@/components/hisaab/period-picker"
import { SectionHeading } from "@/components/hisaab/section-heading"
import { SpendingDonut } from "@/components/hisaab/spending-donut"
import {
  filterExpenses,
  parseExpenseFilter,
  summarizeExpenses,
} from "@/lib/expense-filter"
import { categoryTotals, monthTotals } from "@/lib/insights"
import { formatMoney, formatMoneyShort } from "@/lib/money"
import { cn } from "@/lib/utils"

export type InsightExpense = Pick<
  ExpenseRow,
  | "description"
  | "groupAmountMinor"
  | "date"
  | "category"
  | "createdBy"
  | "payers"
  | "splits"
>

export function InsightsView({
  groupId,
  currency,
  viewerId,
  members,
  expenses,
  today,
}: {
  groupId: string
  currency: string
  viewerId: string
  members: MemberLike[]
  expenses: InsightExpense[]
  /// The current calendar day, `yyyy-MM-dd`.
  today: string
}) {
  const [period, setPeriod] = useState<{
    from: string | null
    to: string | null
  }>({ from: null, to: null })
  const shown = filterExpenses(expenses, {
    ...parseExpenseFilter({}),
    ...period,
  })
  const { totalMinor } = summarizeExpenses(shown, [viewerId])
  const people = members
    .map((member) => ({
      ...member,
      ...summarizeExpenses(shown, [member.userId]),
    }))
    .sort((a, b) => b.shareMinor - a.shareMinor)
  const largestShare = Math.max(1, ...people.map((p) => p.shareMinor))
  const months = monthTotals(expenses, new Date(today))
  const largestMonth = Math.max(1, ...months.map((m) => m.amountMinor))

  return (
    <div className="space-y-8 pb-8">
      <PeriodPicker period={period} onChange={setPeriod} />

      {totalMinor <= 0 ? (
        <p className="rounded-2xl border border-dashed px-4 py-8 text-center text-sm text-muted-foreground">
          Nothing was spent in this period.
        </p>
      ) : (
        <>
          <section>
            <SectionHeading>Where it went</SectionHeading>
            <SpendingDonut
              totals={categoryTotals(expenses, shown)}
              currency={currency}
              groupId={groupId}
              query={period.from ? `&from=${period.from}&to=${period.to}` : ""}
            />
          </section>

          <section>
            <SectionHeading>Each person’s share</SectionHeading>
            <ul className="space-y-4 rounded-2xl border bg-card p-5">
              {people.map((person) => (
                <li key={person.userId} className="flex items-center gap-3">
                  <MemberAvatar member={person} />
                  <div className="min-w-0 flex-1">
                    <div className="flex items-baseline justify-between gap-3 text-sm">
                      <span className="min-w-0 truncate">
                        {person.userId === viewerId ? "You" : person.name}
                      </span>
                      <Money
                        minor={person.shareMinor}
                        currency={currency}
                        className="shrink-0 font-medium"
                      />
                    </div>
                    <div className="mt-1.5 h-1 rounded-full bg-muted">
                      <div
                        className="h-full rounded-full bg-brand transition-[width] duration-500 ease-spring"
                        style={{
                          width: `${(person.shareMinor / largestShare) * 100}%`,
                        }}
                      />
                    </div>
                    <p className="mt-1 text-xs text-muted-foreground">
                      paid{" "}
                      <Money minor={person.paidMinor} currency={currency} />
                    </p>
                  </div>
                </li>
              ))}
            </ul>
          </section>
        </>
      )}

      <section>
        <SectionHeading>Last six months</SectionHeading>
        <ol className="flex h-52 gap-2 rounded-2xl border bg-card p-5 sm:gap-4">
          {months.map(({ month, amountMinor }, index) => (
            <li
              key={month}
              title={`${format(new Date(`${month}-15`), "MMMM yyyy")}: ${formatMoney(amountMinor, currency)}`}
              className="flex min-w-0 flex-1 flex-col items-center justify-end gap-1.5"
            >
              <span className="tabular text-[0.6875rem] whitespace-nowrap text-muted-foreground">
                {amountMinor > 0
                  ? formatMoneyShort(amountMinor, currency)
                  : "–"}
              </span>
              <span
                className={cn(
                  "w-full max-w-10 rounded-t-[4px]",
                  index === months.length - 1 ? "bg-brand" : "bg-border"
                )}
                style={{
                  height: `${Math.max(2, (amountMinor / largestMonth) * 112)}px`,
                }}
              />
              <span className="text-xs text-muted-foreground">
                {format(new Date(`${month}-15`), "MMM")}
              </span>
            </li>
          ))}
        </ol>
      </section>
    </div>
  )
}
