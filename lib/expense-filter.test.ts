import { describe, expect, it } from "vitest"

import {
  expenseFilterQuery,
  filterExpenses,
  isFiltered,
  parseExpenseFilter,
  summarizeExpenses,
} from "./expense-filter"

const split = (ids: string[], each: number) =>
  ids.map((userId) => ({ userId, amountMinor: each }))

const dinner = {
  id: "dinner",
  description: "Dinner",
  groupAmountMinor: 90_000,
  date: new Date("2026-12-10"),
  category: { id: "food", label: "Food" },
  createdBy: { id: "chandra" },
  payers: [{ userId: "asha", amountMinor: 90_000 }],
  splits: split(["asha", "biju", "chandra"], 30_000),
}
const cab = {
  id: "cab",
  description: "Cab",
  groupAmountMinor: 60_000,
  date: new Date("2026-12-12"),
  category: null,
  createdBy: { id: "asha" },
  payers: [
    { userId: "biju", amountMinor: 40_000 },
    { userId: "chandra", amountMinor: 20_000 },
  ],
  splits: split(["asha", "biju", "chandra"], 20_000),
}
const all = [dinner, cab]

const run = (params: Record<string, string>) =>
  filterExpenses(all, parseExpenseFilter(params)).map((expense) => expense.id)

describe("filterExpenses", () => {
  it("returns everything when nothing is selected", () => {
    expect(run({})).toEqual(["dinner", "cab"])
  })

  it("matches on who paid, whoever added it", () => {
    expect(run({ paidBy: "asha" })).toEqual(["dinner"])
  })

  it("matches any of several people, and any payer of a shared bill", () => {
    expect(run({ paidBy: "asha,chandra" })).toEqual(["dinner", "cab"])
    expect(run({ paidBy: "chandra" })).toEqual(["cab"])
  })

  it("combines filters", () => {
    expect(run({ paidBy: "asha,biju", addedBy: "asha" })).toEqual(["cab"])
    expect(run({ paidBy: "biju", category: "food" })).toEqual([])
  })

  it("treats both date bounds as inclusive", () => {
    expect(run({ from: "2026-12-10", to: "2026-12-10" })).toEqual(["dinner"])
    expect(run({ from: "2026-12-11" })).toEqual(["cab"])
  })
})

describe("the URL form", () => {
  it("round-trips", () => {
    const params = {
      paidBy: "asha,biju",
      addedBy: "chandra",
      category: "food",
      from: "2026-12-01",
      to: "2026-12-31",
    }
    const filter = parseExpenseFilter(params)
    const query = new URLSearchParams(expenseFilterQuery(filter))
    expect(Object.fromEntries(query)).toEqual(params)
  })

  it("ignores malformed dates and empty values", () => {
    const filter = parseExpenseFilter({ from: "yesterday", paidBy: "," })
    expect(isFiltered(filter)).toBe(false)
  })
})

describe("summarizeExpenses", () => {
  it("counts only the selected people's money as paid", () => {
    expect(summarizeExpenses([cab], ["biju"])).toEqual({
      totalMinor: 60_000,
      paidMinor: 40_000,
      shareMinor: 20_000,
    })
  })

  it("adds several people together", () => {
    expect(summarizeExpenses(all, ["asha", "biju"])).toEqual({
      totalMinor: 150_000,
      paidMinor: 130_000,
      shareMinor: 100_000,
    })
  })
})
