"use client"

import { useState } from "react"
import { Minus, Plus } from "lucide-react"

import { CategoryIcon } from "@/components/hisaab/category-icon"
import { Glide } from "@/components/motion/glide"
import { LitCard, LitState } from "@/components/motion/lit-card"
import { RollingMoney } from "@/components/motion/rolling-money"
import { haptic } from "@/lib/haptics"
import { formatMoney } from "@/lib/money"
import { toneOf } from "@/lib/tone"
import { cn } from "@/lib/utils"

const PEOPLE = [
  { id: "you", name: "You", initials: "Y" },
  { id: "asha", name: "Asha", initials: "A" },
  { id: "rohan", name: "Rohan", initials: "R" },
  { id: "meera", name: "Meera", initials: "M" },
]

const TOTAL = 600_000
const METHODS = ["Equally", "By shares"] as const
type Method = (typeof METHODS)[number]

/// Splits to the paisa: whatever is left after rounding down goes to the first
/// people in the list, one paisa each, so the parts always add back up.
function divide(weights: number[]): number[] {
  const sum = weights.reduce((a, b) => a + b, 0)
  if (sum === 0) return weights.map(() => 0)
  const parts = weights.map((w) => Math.floor((TOTAL * w) / sum))
  let left = TOTAL - parts.reduce((a, b) => a + b, 0)
  for (let i = 0; left > 0; i = (i + 1) % parts.length) {
    if (weights[i] > 0) {
      parts[i] += 1
      left -= 1
    }
  }
  return parts
}

/// The landing page's one working part. A real bill, really split, with the
/// same pill, digits and card the app uses — so the first thing a visitor
/// touches is the product and not a picture of it.
export function SplitDemo({ className }: { className?: string }) {
  const [method, setMethod] = useState<Method>("Equally")
  const [inOn, setInOn] = useState<Record<string, boolean>>({
    you: true,
    asha: true,
    rohan: true,
    meera: true,
  })
  const [shares, setShares] = useState<Record<string, number>>({
    you: 1,
    asha: 1,
    rohan: 2,
    meera: 1,
  })

  const weights = PEOPLE.map((p) =>
    inOn[p.id] ? (method === "Equally" ? 1 : shares[p.id]) : 0
  )
  const parts = divide(weights)
  const owedToYou = TOTAL - parts[0]
  const count = weights.filter((w) => w > 0).length

  function toggle(id: string) {
    const next = { ...inOn, [id]: !inOn[id] }
    // Somebody has to have eaten.
    if (!Object.values(next).some(Boolean)) return
    haptic("tick")
    setInOn(next)
  }

  function step(id: string, by: number) {
    const value = Math.min(9, Math.max(1, shares[id] + by))
    if (value === shares[id]) return
    haptic("tick")
    setShares({ ...shares, [id]: value })
  }

  return (
    <div className={cn("layer rounded-3xl p-4 md:p-6", className)}>
      <div className="flex items-center gap-4 px-2">
        <span className="grid size-10 shrink-0 place-items-center rounded-lg bg-muted">
          <CategoryIcon categoryKey="food" />
        </span>
        <span className="min-w-0 flex-1">
          <span className="block truncate text-sm font-semibold">
            Dinner at Britannia
          </span>
          <span className="block text-xs text-muted-foreground">
            You paid the bill
          </span>
        </span>
        <span className="tabular text-xl font-semibold">
          {formatMoney(TOTAL, "INR")}
        </span>
      </div>

      <div
        role="group"
        aria-label="How to split"
        className="chip relative isolate mt-6 grid grid-cols-2 rounded-full p-1"
      >
        {METHODS.map((item) => (
          <button
            key={item}
            type="button"
            aria-pressed={method === item}
            onClick={() => {
              if (method === item) return
              haptic("tick")
              setMethod(item)
            }}
            className={cn(
              "relative isolate h-10 rounded-full text-sm font-semibold transition-colors",
              method === item
                ? "text-primary-foreground"
                : "text-muted-foreground hover:text-foreground"
            )}
          >
            {method === item && <Glide id="landing-split" />}
            {item}
          </button>
        ))}
      </div>

      <ul className="mt-4">
        {PEOPLE.map((person, index) => {
          const on = inOn[person.id]
          return (
            <li
              key={person.id}
              className="flex h-14 items-center gap-4 border-t px-2 first:border-t-0"
            >
              <button
                type="button"
                aria-pressed={on}
                onClick={() => toggle(person.id)}
                className="flex min-w-0 flex-1 items-center gap-4 text-left"
              >
                <span
                  className={cn(
                    "grid size-8 shrink-0 place-items-center rounded-full text-xs font-semibold transition-colors",
                    on
                      ? "bg-primary text-primary-foreground"
                      : "bg-muted text-muted-foreground"
                  )}
                >
                  {person.initials}
                </span>
                <span
                  className={cn(
                    "truncate text-sm font-semibold transition-colors",
                    !on && "text-muted-foreground line-through"
                  )}
                >
                  {person.name}
                </span>
              </button>

              {method === "By shares" && on && (
                <span className="flex items-center gap-2">
                  <button
                    type="button"
                    aria-label={`Fewer shares for ${person.name}`}
                    onClick={() => step(person.id, -1)}
                    className="chip grid size-8 place-items-center rounded-full"
                  >
                    <Minus className="size-4" />
                  </button>
                  <span className="tabular w-4 text-center text-sm font-semibold">
                    {shares[person.id]}
                  </span>
                  <button
                    type="button"
                    aria-label={`More shares for ${person.name}`}
                    onClick={() => step(person.id, 1)}
                    className="chip grid size-8 place-items-center rounded-full"
                  >
                    <Plus className="size-4" />
                  </button>
                </span>
              )}

              <span
                className={cn(
                  "tabular w-20 shrink-0 text-right text-sm font-semibold",
                  !on && "text-muted-foreground"
                )}
              >
                {on ? formatMoney(parts[index], "INR") : "not in"}
              </span>
            </li>
          )
        })}
      </ul>

      <LitCard tone={toneOf(owedToYou)} className="mt-4">
        <LitState>
          {owedToYou > 0 ? "You are owed" : "Nobody owes you"}
        </LitState>
        <p className="mt-2 text-4xl font-bold">
          <RollingMoney minor={owedToYou} />
        </p>
        <p className="mt-2 text-xs text-muted-foreground">
          {count === 1
            ? "Tap a name to add them back in."
            : "Tap a name to take them out of the bill."}
        </p>
      </LitCard>
    </div>
  )
}
