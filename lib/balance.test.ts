import { describe, expect, it } from "vitest"

import {
  type GroupLedger,
  type Transfer,
  netBalances,
  pairwiseBalances,
  simplifyDebts,
} from "./balance"
import { computeSplits } from "./split"

function equalExpense(total: number, payer: string, members: string[]) {
  return {
    payers: [{ userId: payer, amountMinor: total }],
    splits: computeSplits(total, { method: "EQUAL", participants: members }),
  }
}

const members = ["asha", "biju", "chandra"]

describe("netBalances", () => {
  it("nets to zero across the group", () => {
    const ledger: GroupLedger = {
      expenses: [
        equalExpense(90_000, "asha", members),
        equalExpense(30_000, "biju", members),
      ],
      settlements: [],
    }
    const balances = netBalances(ledger)
    expect(balances.reduce((s, b) => s + b.netMinor, 0)).toBe(0)
    // Asha paid 900; the group spent 1200, so her share is 400 → owed 500.
    expect(balances.find((b) => b.userId === "asha")!.netMinor).toBe(50_000)
  })

  it("treats a settlement as the mirror of an expense", () => {
    const ledger: GroupLedger = {
      expenses: [equalExpense(30_000, "asha", ["asha", "biju"])],
      settlements: [
        { fromUserId: "biju", toUserId: "asha", amountMinor: 15_000 },
      ],
    }
    expect(netBalances(ledger).every((b) => b.netMinor === 0)).toBe(true)
  })

  it("handles multiple payers on one expense", () => {
    const ledger: GroupLedger = {
      expenses: [
        {
          payers: [
            { userId: "asha", amountMinor: 60_000 },
            { userId: "biju", amountMinor: 30_000 },
          ],
          splits: computeSplits(90_000, {
            method: "EQUAL",
            participants: members,
          }),
        },
      ],
      settlements: [],
    }
    const balances = netBalances(ledger)
    expect(balances.reduce((s, b) => s + b.netMinor, 0)).toBe(0)
    expect(balances.find((b) => b.userId === "chandra")!.netMinor).toBe(-30_000)
  })
})

describe("pairwiseBalances", () => {
  it("cancels opposite debts between the same pair", () => {
    const ledger: GroupLedger = {
      expenses: [
        equalExpense(20_000, "asha", ["asha", "biju"]),
        equalExpense(20_000, "biju", ["asha", "biju"]),
      ],
      settlements: [],
    }
    expect(pairwiseBalances(ledger)).toEqual([])
  })

  it("reports the direction of a one-sided debt", () => {
    const ledger: GroupLedger = {
      expenses: [equalExpense(20_000, "asha", ["asha", "biju"])],
      settlements: [],
    }
    expect(pairwiseBalances(ledger)).toEqual([
      { fromUserId: "biju", toUserId: "asha", amountMinor: 10_000 },
    ])
  })
})

describe("simplifyDebts", () => {
  it("preserves every net position", () => {
    const balances = [
      { userId: "asha", netMinor: 60_000 },
      { userId: "biju", netMinor: -10_000 },
      { userId: "chandra", netMinor: -50_000 },
    ]
    const transfers = simplifyDebts(balances)

    // Paying moves a debtor's net up; being paid moves a creditor's net down.
    // Applying every transfer must leave the whole group at zero.
    const remaining = new Map(balances.map((b) => [b.userId, b.netMinor]))
    for (const t of transfers) {
      remaining.set(t.fromUserId, remaining.get(t.fromUserId)! + t.amountMinor)
      remaining.set(t.toUserId, remaining.get(t.toUserId)! - t.amountMinor)
    }
    for (const balance of balances) {
      expect(remaining.get(balance.userId)).toBe(0)
    }
  })

  it("needs at most n-1 transfers", () => {
    const balances = [
      { userId: "a", netMinor: 50_000 },
      { userId: "b", netMinor: 30_000 },
      { userId: "c", netMinor: -40_000 },
      { userId: "d", netMinor: -40_000 },
    ]
    expect(simplifyDebts(balances).length).toBeLessThanOrEqual(3)
  })

  it("produces nothing when everyone is square", () => {
    expect(simplifyDebts([{ userId: "a", netMinor: 0 }])).toEqual([])
  })

  it("is deterministic across runs", () => {
    const balances = [
      { userId: "zoe", netMinor: 20_000 },
      { userId: "ali", netMinor: -10_000 },
      { userId: "mia", netMinor: -10_000 },
    ]
    expect(simplifyDebts(balances)).toEqual(simplifyDebts(balances))
  })
})

describe("simplifying a real group", () => {
  const nets = (transfers: Transfer[]) => {
    const net: Record<string, number> = {}
    for (const t of transfers) {
      net[t.toUserId] = (net[t.toUserId] ?? 0) + t.amountMinor
      net[t.fromUserId] = (net[t.fromUserId] ?? 0) - t.amountMinor
    }
    return Object.fromEntries(Object.entries(net).filter(([, v]) => v !== 0))
  }
  const owe = (from: string, to: string, amount: number) => ({
    payers: [{ userId: to, amountMinor: amount }],
    splits: [{ userId: from, amountMinor: amount }],
  })
  const simplify = (ledger: GroupLedger) => {
    const direct = pairwiseBalances(ledger)
    return { direct, simple: simplifyDebts(netBalances(ledger), direct) }
  }

  it("does not turn three debts into four", () => {
    const { direct, simple } = simplify({
      expenses: [
        owe("biju", "asha", 300),
        owe("chandra", "asha", 200),
        owe("dev", "esha", 400),
      ],
      settlements: [],
    })
    expect(simple).toHaveLength(3)
    expect(new Set(simple)).toEqual(new Set(direct))
  })

  it("cuts out the middle person", () => {
    const { simple } = simplify({
      expenses: [owe("asha", "biju", 500), owe("biju", "chandra", 500)],
      settlements: [],
    })
    expect(simple).toEqual([
      { fromUserId: "asha", toUserId: "chandra", amountMinor: 500 },
    ])
  })

  it("changes nothing when no payment would be saved", () => {
    const { direct, simple } = simplify({
      expenses: [owe("asha", "biju", 1000), owe("biju", "chandra", 500)],
      settlements: [],
    })
    expect(simple).toEqual(direct)
  })

  it("settles everyone exactly, never in more payments, for any group", () => {
    let seed = 11
    const random = (n: number) => {
      seed = (seed * 48271) % 2147483647
      return seed % n
    }
    for (let round = 0; round < 3000; round++) {
      const people = [..."abcdefgh"].slice(0, 3 + random(6))
      const pick = () => people[random(people.length)]!
      const ledger: GroupLedger = {
        expenses: Array.from({ length: 1 + random(8) }, () => {
          const total = 3 + random(100_000)
          const first = 1 + random(total - 1)
          const [one, two] = [pick(), pick()]
          const chosen = people.filter(() => random(2))
          return {
            payers:
              one === two
                ? [{ userId: one, amountMinor: total }]
                : [
                    { userId: one, amountMinor: first },
                    { userId: two, amountMinor: total - first },
                  ],
            splits: computeSplits(total, {
              method: "EQUAL",
              participants: chosen.length > 0 ? chosen : people,
            }),
          }
        }),
        settlements: [
          { fromUserId: "a", toUserId: "b", amountMinor: random(5000) },
        ],
      }
      const { direct, simple } = simplify(ledger)
      const expected = Object.fromEntries(
        netBalances(ledger)
          .filter((b) => b.netMinor !== 0)
          .map((b) => [b.userId, b.netMinor])
      )
      expect(nets(direct)).toEqual(expected)
      expect(nets(simple)).toEqual(expected)
      expect(simple.length).toBeLessThanOrEqual(direct.length)
      expect(simple.length).toBeLessThanOrEqual(
        Math.max(0, Object.keys(expected).length - 1)
      )
      expect(simple.every((t) => t.amountMinor > 0)).toBe(true)
    }
  })

  it("stays quick and correct for a large group", () => {
    for (const size of [14, 60]) {
      const balances = Array.from({ length: size }, (_, i) => ({
        userId: `u${i}`,
        netMinor: i < size - 1 ? (i % 2 ? 1 : -1) * (i * 137 + 11) : 0,
      }))
      balances[size - 1]!.netMinor = -balances.reduce(
        (sum, b) => sum + b.netMinor,
        0
      )
      const started = performance.now()
      const simple = simplifyDebts(balances)
      expect(performance.now() - started).toBeLessThan(250)
      expect(nets(simple)).toEqual(
        Object.fromEntries(balances.map((b) => [b.userId, b.netMinor]))
      )
      expect(simple.length).toBeLessThan(size)
    }
  })
})
