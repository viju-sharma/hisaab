import { type FilterableExpense } from "@/lib/expense-filter"
import type { Minor } from "@/lib/money"

type InsightExpense = Omit<FilterableExpense, "category"> & {
  category: { id: string; key: string; label: string } | null
}

export type CategoryTotal = {
  /// Null for expenses nobody put in a category.
  id: string | null
  key: string | null
  label: string
  amountMinor: Minor
  /// Which chart colour it wears, or null for the grey "Other".
  color: number | null
}

/// More slices than this stop being readable, so the rest share one.
export const CHART_COLORS = 5

/// `all` decides the colours and `shown` the amounts, so a category keeps its
/// colour whichever period is picked.
export function categoryTotals(
  all: InsightExpense[],
  shown: InsightExpense[]
): CategoryTotal[] {
  const total = (expenses: InsightExpense[]) => {
    const sums = new Map<string | null, CategoryTotal>()
    for (const { category, groupAmountMinor } of expenses) {
      const id = category?.id ?? null
      const entry = sums.get(id) ?? {
        id,
        key: category?.key ?? null,
        label: category?.label ?? "Uncategorised",
        amountMinor: 0,
        color: null,
      }
      entry.amountMinor += groupAmountMinor
      sums.set(id, entry)
    }
    return [...sums.values()].sort(
      (a, b) => b.amountMinor - a.amountMinor || a.label.localeCompare(b.label)
    )
  }

  const ranked = total(all)
    .filter((entry) => entry.id !== null)
    .slice(0, CHART_COLORS)
    .map((entry) => entry.id)
  return total(shown).map((entry) => {
    const color = ranked.indexOf(entry.id)
    return { ...entry, color: color < 0 ? null : color }
  })
}

/// The slices of the donut: coloured categories in colour order, then one for
/// everything else.
export function donutSlices(totals: CategoryTotal[]) {
  const slices = totals
    .filter((entry) => entry.color !== null)
    .sort((a, b) => a.color! - b.color!)
    .map(({ label, amountMinor, color }) => ({ label, amountMinor, color }))
  const other = totals
    .filter((entry) => entry.color === null)
    .reduce((sum, entry) => sum + entry.amountMinor, 0)
  return other > 0
    ? [...slices, { label: "Other", amountMinor: other, color: null }]
    : slices
}

/// Oldest first, with the empty months in between. Ends with the current month,
/// or later if something is dated ahead.
export function monthTotals(
  expenses: Pick<InsightExpense, "date" | "groupAmountMinor">[],
  today: Date,
  count = 6
): { month: string; amountMinor: Minor }[] {
  const sums = new Map<string, Minor>()
  for (const { date, groupAmountMinor } of expenses) {
    const month = date.toISOString().slice(0, 7)
    sums.set(month, (sums.get(month) ?? 0) + groupAmountMinor)
  }
  const last = [today.toISOString().slice(0, 7), ...sums.keys()].sort().at(-1)!
  const [year, month] = last.split("-").map(Number) as [number, number]
  return Array.from({ length: count }, (_, index) => {
    const key = new Date(Date.UTC(year, month - count + index, 1))
      .toISOString()
      .slice(0, 7)
    return { month: key, amountMinor: sums.get(key) ?? 0 }
  })
}
