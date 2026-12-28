import { describe, expect, it } from "vitest"

import { datePresets, filterExpenses, parseExpenseFilter } from "./expense-filter"
import { categoryTotals, donutSlices, monthTotals } from "./insights"

const expense = (day: string, amount: number, category: string | null) => ({
  description: `${category} on ${day}`,
  groupAmountMinor: amount,
  date: new Date(`${day}T00:00:00Z`),
  category: category ? { id: category, key: category, label: category } : null,
  createdBy: { id: "asha" },
  payers: [{ userId: "asha", amountMinor: amount }],
  splits: [{ userId: "biju", amountMinor: amount }],
})

const all = [
  expense("2026-10-31", 700, "rent"),
  expense("2026-12-01", 600, "food"),
  expense("2026-12-02", 500, "fuel"),
  expense("2026-12-03", 400, "gifts"),
  expense("2026-12-04", 300, "travel"),
  expense("2026-12-05", 200, "health"),
  expense("2026-12-06", 100, null),
]

describe("insights", () => {
  it("folds small and uncategorised spending into Other and still adds up", () => {
    const slices = donutSlices(categoryTotals(all, all))
    expect(slices.map((slice) => slice.label)).toEqual([
      "rent",
      "food",
      "fuel",
      "gifts",
      "travel",
      "Other",
    ])
    expect(slices.at(-1)!.amountMinor).toBe(300)
    expect(slices.reduce((sum, slice) => sum + slice.amountMinor, 0)).toBe(2800)
  })

  it("keeps a category's colour when the period changes", () => {
    const december = all.slice(1)
    const color = (totals: ReturnType<typeof categoryTotals>) =>
      totals.find((entry) => entry.id === "food")!.color
    expect(color(categoryTotals(all, december))).toBe(
      color(categoryTotals(all, all))
    )
  })

  it("keeps empty months", () => {
    const months = monthTotals(all, new Date("2026-12-28T00:00:00Z"))
    expect(months.map((entry) => entry.month)).toEqual([
      "2026-07",
      "2026-08",
      "2026-09",
      "2026-10",
      "2026-11",
      "2026-12",
    ])
    expect(months.map((entry) => entry.amountMinor)).toEqual([
      0, 0, 0, 700, 0, 2100,
    ])
  })
})

describe("filters", () => {
  it("offers whole months, across a year end", () => {
    const presets = datePresets(new Date(2027, 0, 31))
    const range = (label: string) => {
      const { from, to } = presets.find((preset) => preset.label === label)!
      return [from, to]
    }
    expect(range("This month")).toEqual(["2027-01-01", "2027-01-31"])
    expect(range("Last month")).toEqual(["2026-12-01", "2026-12-31"])
    expect(range("Last 3 months")).toEqual(["2026-11-01", "2027-01-31"])
    expect(range("This year")).toEqual(["2027-01-01", "2027-12-31"])
  })

  it("searches words and keeps to the people involved", () => {
    const find = (params: Record<string, string>, viewer?: string) =>
      filterExpenses(all, parseExpenseFilter(params), viewer).length
    expect(find({ q: " FOOD " })).toBe(1)
    expect(find({ mine: "1" }, "biju")).toBe(7)
    expect(find({ mine: "1" }, "dev")).toBe(0)
  })
})
