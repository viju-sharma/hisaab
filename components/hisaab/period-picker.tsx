"use client"

import { datePresets } from "@/lib/expense-filter"
import { cn } from "@/lib/utils"

type Period = { from: string | null; to: string | null }

/// One row of named periods.
export function PeriodPicker({
  period,
  onChange,
}: {
  period: Period
  onChange: (next: Period) => void
}) {
  return (
    <div
      role="group"
      aria-label="Period"
      className="-mx-4 flex gap-1.5 overflow-x-auto px-4 md:mx-0 md:px-0"
    >
      {datePresets(new Date()).map(({ label, from, to }) => {
        const active = from === period.from && to === period.to
        return (
          <button
            key={label}
            type="button"
            aria-pressed={active}
            onClick={() => onChange({ from, to })}
            className={cn(
              "shrink-0 rounded-full border px-3 py-1.5 text-sm transition-colors",
              active
                ? "border-foreground bg-foreground text-background"
                : "text-muted-foreground hover:border-foreground/30 hover:text-foreground"
            )}
          >
            {label}
          </button>
        )
      })}
    </div>
  )
}
