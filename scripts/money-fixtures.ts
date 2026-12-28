import { mkdirSync, writeFileSync } from "node:fs"

import { CURRENCIES, currencyExponent } from "../lib/currency"
import { formatMoney, parseAmountToMinor } from "../lib/money"
import { type SplitInput, computeSplits } from "../lib/split"

/// Writes what lib/split.ts and lib/money.ts actually answer, so the phone
/// apps' own copies can be tested against them. Rerun after changing either:
///   pnpm fixtures
let seed = 42
const random = (max: number) => {
  seed = (seed * 1103515245 + 12345) % 2147483648
  return seed % max
}
const people = ["cb", "ca", "ce", "cd", "cc", "cf", "cg"]
const attempt = (total: number, input: SplitInput) => {
  try {
    const result = computeSplits(total, input).map((entry) => [
      entry.userId,
      entry.amountMinor,
    ])
    return { total, input, result }
  } catch {
    return { total, input, result: null }
  }
}

const splits = Array.from({ length: 300 }, (_, index) => {
  const total = 1 + random(index % 3 === 0 ? 2_000_000_000 : 100_000)
  const group = people.slice(0, 1 + random(people.length))
  switch (index % 4) {
    case 0:
      return attempt(total, { method: "EQUAL", participants: group })
    case 1:
      return attempt(total, {
        method: "SHARES",
        shares: group.map((userId) => ({ userId, weight: random(6) })),
      })
    case 2: {
      let left = 10_000
      const percents = group.map((userId, position) => {
        const percentBp =
          position === group.length - 1 ? left : random(left + 1)
        left -= percentBp
        return { userId, percentBp }
      })
      if (index % 20 === 2) percents[0]!.percentBp += 1
      return attempt(total, { method: "PERCENT", percents })
    }
    default: {
      let left = total
      const amounts = group.map((userId, position) => {
        const amountMinor =
          position === group.length - 1 ? left : random(left + 1)
        left -= amountMinor
        return { userId, amountMinor }
      })
      if (index % 20 === 3) amounts[0]!.amountMinor += 1
      return attempt(total, { method: "EXACT", amounts })
    }
  }
})

const amounts = [
  0, 5, 99, 100, 12_345, 120_000, 12_000_000, 1_234_567_890, -4_550,
]
const format = CURRENCIES.flatMap(({ code }) =>
  amounts.map((minor) => ({ code, minor, text: formatMoney(minor, code) }))
)
const parse = [
  "",
  ".",
  "1",
  "19.99",
  "19.999",
  ".5",
  "1,20,000",
  "₹ 45.5",
  "-3",
  "abc",
  "1.2.3",
  "007",
].flatMap((text) =>
  ["INR", "JPY"].map((code) => ({
    code,
    text,
    minor: parseAmountToMinor(text, code),
  }))
)

const directory = "android/app/src/test/resources"
mkdirSync(directory, { recursive: true })
writeFileSync(
  `${directory}/money-fixtures.json`,
  JSON.stringify({
    exponents: Object.fromEntries(
      CURRENCIES.map(({ code }) => [code, currencyExponent(code)])
    ),
    splits,
    format,
    parse,
  })
)
