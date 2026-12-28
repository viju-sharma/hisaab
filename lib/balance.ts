import type { Minor } from "@/lib/money"

/// Ledger rows reduced to the only shape balance maths needs. Amounts are
/// already in the group's currency (Expense.groupAmountMinor), so this module
/// never touches exchange rates.
export type LedgerEntry = {
  /// Positive: this person put money in. Negative: this person consumed it.
  userId: string
  amountMinor: Minor
}

export type NetBalance = {
  userId: string
  /// Positive means the group owes them; negative means they owe the group.
  netMinor: Minor
}

export type Transfer = {
  fromUserId: string
  toUserId: string
  amountMinor: Minor
}

export type GroupLedger = {
  expenses: {
    payers: LedgerEntry[]
    splits: LedgerEntry[]
  }[]
  settlements: {
    fromUserId: string
    toUserId: string
    amountMinor: Minor
  }[]
}

/// net = paid − owed − sent + received. A settlement is just the mirror of an
/// expense: paying someone reduces what you are owed.
export function netBalances(ledger: GroupLedger): NetBalance[] {
  const net = new Map<string, Minor>()
  const add = (userId: string, amount: Minor) =>
    net.set(userId, (net.get(userId) ?? 0) + amount)

  for (const expense of ledger.expenses) {
    for (const payer of expense.payers) add(payer.userId, payer.amountMinor)
    for (const split of expense.splits) add(split.userId, -split.amountMinor)
  }
  for (const settlement of ledger.settlements) {
    add(settlement.fromUserId, settlement.amountMinor)
    add(settlement.toUserId, -settlement.amountMinor)
  }

  return [...net.entries()]
    .map(([userId, netMinor]) => ({ userId, netMinor }))
    .sort((a, b) => b.netMinor - a.netMinor || a.userId.localeCompare(b.userId))
}

/// Who owes whom, without simplification: the honest history of each pair.
/// Every expense is attributed proportionally to the people who actually paid
/// it, so "you owe Asha ₹450" traces back to real transactions.
export function pairwiseBalances(ledger: GroupLedger): Transfer[] {
  const pairs = new Map<string, Minor>()

  const addPair = (debtor: string, creditor: string, amount: Minor) => {
    if (debtor === creditor || amount === 0) return
    // Store each pair under one canonical key so opposite directions cancel.
    const [a, b] = [debtor, creditor].sort()
    const signed = debtor === a ? amount : -amount
    pairs.set(`${a}|${b}`, (pairs.get(`${a}|${b}`) ?? 0) + signed)
  }

  for (const expense of ledger.expenses) {
    const paidTotal = expense.payers.reduce((s, p) => s + p.amountMinor, 0)
    if (paidTotal === 0) continue

    // Each split is shared across the payers in proportion to what each put in.
    // Rounding running totals, not each share, makes the shares add back up to
    // exactly what was split and paid, so no stray paisa is left owing.
    let owedBefore = 0
    for (const split of expense.splits) {
      const owedAfter = owedBefore + split.amountMinor
      let paid = 0
      let reachedBefore = 0
      let reachedAfter = 0
      expense.payers.forEach((payer, index) => {
        paid += payer.amountMinor
        const last = index === expense.payers.length - 1
        const before = last
          ? owedBefore
          : Math.round((owedBefore * paid) / paidTotal)
        const after = last
          ? owedAfter
          : Math.round((owedAfter * paid) / paidTotal)
        addPair(
          split.userId,
          payer.userId,
          after - reachedAfter - (before - reachedBefore)
        )
        reachedBefore = before
        reachedAfter = after
      })
      owedBefore = owedAfter
    }
  }
  for (const settlement of ledger.settlements) {
    addPair(settlement.toUserId, settlement.fromUserId, settlement.amountMinor)
  }

  const transfers: Transfer[] = []
  for (const [key, amount] of pairs) {
    if (amount === 0) continue
    const [a, b] = key.split("|") as [string, string]
    transfers.push(
      amount > 0
        ? { fromUserId: a, toUserId: b, amountMinor: amount }
        : { fromUserId: b, toUserId: a, amountMinor: -amount }
    )
  }
  return transfers.sort((x, y) => y.amountMinor - x.amountMinor)
}

/// Above this many people with a balance, finding the true minimum is too slow
/// and a close answer is used instead. The work doubles with each person.
const EXACT_LIMIT = 14

/// The fewest payments that settle everyone. `direct` is who owes whom today:
/// those pairs are kept where they can be, and if rearranging would not save a
/// payment the debts are left exactly as they are. Simplifying must never hand
/// people a longer list, or a debt to someone new for no gain.
export function simplifyDebts(
  balances: NetBalance[],
  direct: Transfer[] = []
): Transfer[] {
  const open = balances
    .filter((entry) => entry.netMinor !== 0)
    .sort(
      (a, b) =>
        Math.abs(b.netMinor) - Math.abs(a.netMinor) ||
        a.userId.localeCompare(b.userId)
    )

  const groups =
    open.length <= EXACT_LIMIT ? smallestCircles(open) : matchedPairs(open)
  const simplified = groups.flatMap((group) => settleCircle(group, direct))

  const best =
    direct.length > 0 &&
    direct.length <= simplified.length &&
    settles(direct, balances)
      ? [...direct]
      : simplified
  return best.sort(
    (a, b) =>
      b.amountMinor - a.amountMinor ||
      a.fromUserId.localeCompare(b.fromUserId) ||
      a.toUserId.localeCompare(b.toUserId)
  )
}

/// Splits people into as many groups as possible that each add up to zero. A
/// group of k settles in k−1 payments, so every extra group saves one.
function smallestCircles(open: NetBalance[]): NetBalance[][] {
  const size = 1 << open.length
  const sum = new Float64Array(size)
  const count = new Uint8Array(size)
  const last = new Uint8Array(size)

  for (let mask = 1; mask < size; mask++) {
    const low = 31 - Math.clz32(mask & -mask)
    sum[mask] = sum[mask & (mask - 1)]! + open[low]!.netMinor
    let best = -1
    for (let i = 0; i < open.length; i++) {
      if (!(mask & (1 << i))) continue
      const without = count[mask ^ (1 << i)]!
      if (without > best) {
        best = without
        last[mask] = i
      }
    }
    count[mask] = best + (sum[mask] === 0 ? 1 : 0)
  }

  const circles: NetBalance[][] = []
  let circle: NetBalance[] = []
  for (let mask = size - 1; mask > 0; mask ^= 1 << last[mask]!) {
    if (sum[mask] === 0 && circle.length > 0) {
      circles.push(circle)
      circle = []
    }
    circle.push(open[last[mask]!]!)
  }
  if (circle.length > 0) circles.push(circle)
  return circles
}

/// For large groups: two people who cancel out exactly settle between
/// themselves, and everybody else is settled together.
function matchedPairs(open: NetBalance[]): NetBalance[][] {
  const pairs: NetBalance[][] = []
  const rest: NetBalance[] = []
  for (const entry of open) {
    const match = rest.findIndex((other) => other.netMinor === -entry.netMinor)
    if (match < 0) rest.push(entry)
    else pairs.push([entry, ...rest.splice(match, 1)])
  }
  return rest.length > 0 ? [...pairs, rest] : pairs
}

/// Every payment clears at least one person and the last clears two, so any
/// order needs at most one fewer payment than there are people. That leaves the
/// order free to favour debts that already exist, then the largest amounts.
function settleCircle(circle: NetBalance[], direct: Transfer[]): Transfer[] {
  const left = new Map(circle.map((entry) => [entry.userId, entry.netMinor]))
  const transfers: Transfer[] = []

  const pay = (fromUserId: string, toUserId: string) => {
    const owes = -(left.get(fromUserId) ?? 0)
    const isOwed = left.get(toUserId) ?? 0
    const amountMinor = Math.min(owes, isOwed)
    if (amountMinor <= 0) return
    left.set(fromUserId, amountMinor - owes)
    left.set(toUserId, isOwed - amountMinor)
    transfers.push({ fromUserId, toUserId, amountMinor })
  }

  for (const debt of direct) pay(debt.fromUserId, debt.toUserId)

  for (;;) {
    const ranked = [...left].sort(
      (a, b) => b[1] - a[1] || a[0].localeCompare(b[0])
    )
    const creditor = ranked[0]
    const debtor = ranked.at(-1)
    if (!creditor || !debtor || creditor[1] <= 0 || debtor[1] >= 0) break
    pay(debtor[0], creditor[0])
  }
  return transfers
}

function settles(transfers: Transfer[], balances: NetBalance[]): boolean {
  const left = new Map(balances.map((entry) => [entry.userId, entry.netMinor]))
  for (const { fromUserId, toUserId, amountMinor } of transfers) {
    left.set(fromUserId, (left.get(fromUserId) ?? 0) + amountMinor)
    left.set(toUserId, (left.get(toUserId) ?? 0) - amountMinor)
  }
  return [...left.values()].every((amount) => amount === 0)
}

/// What one member sees on their own row: a single signed number.
export function netFor(balances: NetBalance[], userId: string): Minor {
  return balances.find((entry) => entry.userId === userId)?.netMinor ?? 0
}
