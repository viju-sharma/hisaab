"use client"

import { useState } from "react"
import Link from "next/link"
import { ChevronRight } from "lucide-react"

import { Money } from "@/components/hisaab/money"
import { type CategoryTotal, donutSlices } from "@/lib/insights"
import { formatMoney } from "@/lib/money"
import { cn } from "@/lib/utils"

const RADIUS = 42
const LENGTH = 2 * Math.PI * RADIUS
/// The space between slices, in the same units as LENGTH.
const GAP = 1.6

const inkFor = (color: number | null) =>
  color === null ? "var(--viz-other)" : `var(--viz-${color})`

const share = (part: number, whole: number) => {
  const percent = (part / whole) * 100
  return percent > 0 && percent < 1 ? "<1%" : `${Math.round(percent)}%`
}

/// Where the money went. The ring shows the split at a glance; the list beside
/// it carries every name and figure, and opens the expenses behind each one.
export function SpendingDonut({
  totals,
  currency,
  groupId,
  query,
}: {
  totals: CategoryTotal[]
  currency: string
  groupId: string
  /// The period, as filter parameters for the links.
  query: string
}) {
  // A colour, "other" for the grey slice, or null when nothing is pointed at.
  const [active, setActive] = useState<number | "other" | null>(null)
  const slices = donutSlices(totals)
  const total = slices.reduce((sum, slice) => sum + slice.amountMinor, 0)
  const slot = (color: number | null) => color ?? "other"
  const shown = slices.find((slice) => slot(slice.color) === active)

  const starts = slices.map((_, index) =>
    slices.slice(0, index).reduce((sum, s) => sum + s.amountMinor, 0)
  )

  return (
    <div className="grid items-center gap-5 rounded-2xl border bg-card p-5 sm:grid-cols-[12rem_1fr]">
      <div className="relative mx-auto size-44">
        <svg
          viewBox="0 0 100 100"
          role="img"
          aria-label={`Spending by category: ${slices
            .map((s) => `${s.label} ${share(s.amountMinor, total)}`)
            .join(", ")}`}
          className="size-full -rotate-90"
        >
          {slices.map((slice, index) => {
            const length = (slice.amountMinor / total) * LENGTH
            return (
              <circle
                key={slice.label}
                cx="50"
                cy="50"
                r={RADIUS}
                fill="none"
                stroke={inkFor(slice.color)}
                strokeWidth="13"
                strokeDasharray={`${slices.length > 1 ? Math.max(length - GAP, 0.6) : LENGTH} ${LENGTH}`}
                strokeDashoffset={-(starts[index]! / total) * LENGTH}
                onPointerEnter={() => setActive(slot(slice.color))}
                onPointerLeave={() => setActive(null)}
                className={cn(
                  "transition-opacity duration-200",
                  active !== null &&
                    active !== slot(slice.color) &&
                    "opacity-30"
                )}
              />
            )
          })}
        </svg>
        <div className="pointer-events-none absolute inset-0 flex flex-col items-center justify-center px-9 text-center">
          <span className="max-w-full truncate text-xs text-muted-foreground">
            {shown ? shown.label : "Total"}
          </span>
          <span className="tabular text-base font-semibold">
            {formatMoney(shown?.amountMinor ?? total, currency, {
              compact: (shown?.amountMinor ?? total) >= 10_000_000,
            })}
          </span>
          {shown ? (
            <span className="text-xs text-muted-foreground">
              {share(shown.amountMinor, total)}
            </span>
          ) : null}
        </div>
      </div>

      <ul className="min-w-0">
        {totals.map((entry) => {
          const row = (
            <>
              <span
                aria-hidden
                className="size-2.5 shrink-0 rounded-[2px]"
                style={{ background: inkFor(entry.color) }}
              />
              <span className="min-w-0 flex-1 truncate">{entry.label}</span>
              <Money
                minor={entry.amountMinor}
                currency={currency}
                className="shrink-0 font-medium"
              />
              <span className="tabular w-9 shrink-0 text-right text-xs text-muted-foreground">
                {share(entry.amountMinor, total)}
              </span>
            </>
          )
          const className = "flex items-center gap-2.5 py-2 text-sm"
          return (
            <li key={entry.id ?? "none"}>
              {entry.id ? (
                <Link
                  href={`/groups/${groupId}?category=${entry.id}${query}`}
                  aria-label={`See ${entry.label} expenses, ${formatMoney(entry.amountMinor, currency)}`}
                  onPointerEnter={() => setActive(slot(entry.color))}
                  onPointerLeave={() => setActive(null)}
                  onFocus={() => setActive(slot(entry.color))}
                  onBlur={() => setActive(null)}
                  className={cn(
                    className,
                    "-mx-2 rounded-md px-2 transition-colors hover:bg-muted/60"
                  )}
                >
                  {row}
                  <ChevronRight className="size-3.5 shrink-0 text-muted-foreground" />
                </Link>
              ) : (
                <div className={cn(className, "pr-6")}>{row}</div>
              )}
            </li>
          )
        })}
      </ul>
    </div>
  )
}
