import type { Minor } from "@/lib/money"

/// What the expense list is narrowed to. It lives in the URL rather than in
/// component state, so a filtered view survives a refresh and the back button.
export type ExpenseFilter = {
  /// Words to find in the description or category.
  text: string
  /// Only what the viewer paid for or shares in.
  mine: boolean
  /// Matches an expense any of these people paid towards. Empty means anyone.
  paidBy: string[]
  addedBy: string | null
  categoryId: string | null
  /// Inclusive calendar days, `yyyy-MM-dd`.
  from: string | null
  to: string | null
}

export type FilterableExpense = {
  description: string
  groupAmountMinor: Minor
  date: Date
  category: { id: string; label: string } | null
  createdBy: { id: string }
  payers: { userId: string; amountMinor: Minor }[]
  splits: { userId: string; amountMinor: Minor }[]
}

type SearchParams = Record<string, string | string[] | undefined>

const DAY = /^\d{4}-\d{2}-\d{2}$/

export function parseExpenseFilter(params: SearchParams): ExpenseFilter {
  const one = (key: string) => {
    const value = params[key]
    return (Array.isArray(value) ? value[0] : value) || null
  }
  const day = (key: string) => {
    const value = one(key)
    return value && DAY.test(value) ? value : null
  }

  return {
    text: (one("q") ?? "").trim().slice(0, 60),
    mine: one("mine") === "1",
    paidBy: [...new Set((one("paidBy") ?? "").split(",").filter(Boolean))],
    addedBy: one("addedBy"),
    categoryId: one("category"),
    from: day("from"),
    to: day("to"),
  }
}

/// The inverse of `parseExpenseFilter`: a query string with its `?`, or an
/// empty string when nothing is filtered.
export function expenseFilterQuery(
  filter: ExpenseFilter,
  extra: Record<string, string> = {}
) {
  const params = new URLSearchParams()
  if (filter.text) params.set("q", filter.text)
  if (filter.mine) params.set("mine", "1")
  if (filter.paidBy.length > 0) params.set("paidBy", filter.paidBy.join(","))
  if (filter.addedBy) params.set("addedBy", filter.addedBy)
  if (filter.categoryId) params.set("category", filter.categoryId)
  if (filter.from) params.set("from", filter.from)
  if (filter.to) params.set("to", filter.to)
  for (const [key, value] of Object.entries(extra)) params.set(key, value)

  const query = params.toString()
  return query ? `?${query}` : ""
}

const calendarDay = (year: number, month: number, day: number) =>
  new Date(Date.UTC(year, month, day)).toISOString().slice(0, 10)

/// The periods people ask for by name, so nobody has to fill in two dates for
/// them. `today` is read on the viewer's own calendar.
export function datePresets(today: Date) {
  const year = today.getFullYear()
  const month = today.getMonth()
  const months = (first: number, last: number) => ({
    from: calendarDay(year, month + first, 1),
    to: calendarDay(year, month + last + 1, 0),
  })
  return [
    { label: "Any time", from: null, to: null },
    { label: "This month", ...months(0, 0) },
    { label: "Last month", ...months(-1, -1) },
    { label: "Last 3 months", ...months(-2, 0) },
    {
      label: "This year",
      from: calendarDay(year, 0, 1),
      to: calendarDay(year, 11, 31),
    },
  ]
}

export function isFiltered(filter: ExpenseFilter) {
  return expenseFilterQuery(filter) !== ""
}

export function filterExpenses<T extends FilterableExpense>(
  expenses: T[],
  filter: ExpenseFilter,
  viewerId?: string
): T[] {
  const paidBy = new Set(filter.paidBy)
  const text = filter.text.toLowerCase()

  return expenses.filter((expense) => {
    if (
      text &&
      !expense.description.toLowerCase().includes(text) &&
      !expense.category?.label.toLowerCase().includes(text)
    )
      return false
    if (
      filter.mine &&
      ![...expense.payers, ...expense.splits].some(
        (entry) => entry.userId === viewerId && entry.amountMinor !== 0
      )
    )
      return false
    if (
      paidBy.size > 0 &&
      !expense.payers.some(
        (payer) => paidBy.has(payer.userId) && payer.amountMinor > 0
      )
    )
      return false
    if (filter.addedBy && expense.createdBy.id !== filter.addedBy) return false
    if (filter.categoryId && expense.category?.id !== filter.categoryId)
      return false

    // Expense dates are stored as UTC midnight of the day that was picked.
    const day = expense.date.toISOString().slice(0, 10)
    if (filter.from && day < filter.from) return false
    if (filter.to && day > filter.to) return false
    return true
  })
}

/// The figures above the list. `paid` counts only what these people put in, so
/// it is less than `total` when someone else chipped in on the same expense.
export function summarizeExpenses(
  expenses: FilterableExpense[],
  userIds: string[]
) {
  const people = new Set(userIds)
  const sumFor = (entries: { userId: string; amountMinor: Minor }[]) =>
    entries.reduce(
      (sum, entry) =>
        people.has(entry.userId) ? sum + entry.amountMinor : sum,
      0
    )

  let totalMinor = 0
  let paidMinor = 0
  let shareMinor = 0
  for (const expense of expenses) {
    totalMinor += expense.groupAmountMinor
    paidMinor += sumFor(expense.payers)
    shareMinor += sumFor(expense.splits)
  }
  return { totalMinor, paidMinor, shareMinor }
}
