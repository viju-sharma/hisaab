"use client"

import { useOptimistic, useState, useTransition } from "react"
import { usePathname, useRouter } from "next/navigation"
import { SlidersHorizontal, X } from "lucide-react"

import {
  MemberAvatar,
  type MemberLike,
} from "@/components/hisaab/member-avatar"
import { Button } from "@/components/ui/button"
import { Input } from "@/components/ui/input"
import { Label } from "@/components/ui/label"
import { NativeSelect, NativeSelectOption } from "@/components/ui/native-select"
import {
  type ExpenseFilter,
  expenseFilterQuery,
  isFiltered,
} from "@/lib/expense-filter"
import { cn } from "@/lib/utils"

/// Who paid leads, because it is the question people ask of a shared ledger.
/// Everything else sits behind one button so the list keeps the screen.
export function ExpenseFilters({
  filter: applied,
  people,
  categories,
  viewerId,
}: {
  filter: ExpenseFilter
  people: MemberLike[]
  categories: { id: string; label: string }[]
  viewerId: string
}) {
  const router = useRouter()
  const pathname = usePathname()
  const [pending, startTransition] = useTransition()
  // A chip has to answer the tap at once, and a second tap has to build on the
  // first even if the server has not replied yet.
  const [filter, setFilter] = useOptimistic(applied)

  const extraCount = [
    filter.addedBy,
    filter.categoryId,
    filter.from,
    filter.to,
  ].filter(Boolean).length
  const [open, setOpen] = useState(extraCount > 0)

  const apply = (change: Partial<ExpenseFilter>) => {
    const next = { ...filter, ...change }
    startTransition(() => {
      setFilter(next)
      router.replace(`${pathname}${expenseFilterQuery(next)}`, {
        scroll: false,
      })
    })
  }

  const chip = (active: boolean) =>
    cn(
      "flex shrink-0 items-center gap-2 rounded-full border py-1.5 text-sm transition-colors",
      active
        ? "border-foreground bg-foreground text-background"
        : "text-muted-foreground hover:border-foreground/30 hover:text-foreground"
    )

  return (
    <section aria-label="Filter expenses" aria-busy={pending}>
      <div className="flex items-center justify-between gap-3 pb-2">
        <h2 className="label-mono text-muted-foreground">Paid by</h2>
        <div className="flex items-center gap-1">
          {isFiltered(filter) ? (
            <Button
              variant="ghost"
              size="sm"
              onClick={() =>
                apply({
                  paidBy: [],
                  addedBy: null,
                  categoryId: null,
                  from: null,
                  to: null,
                })
              }
            >
              <X data-icon="inline-start" />
              Clear
            </Button>
          ) : null}
          <Button
            variant="outline"
            size="sm"
            aria-expanded={open}
            aria-controls="more-expense-filters"
            onClick={() => setOpen((current) => !current)}
          >
            <SlidersHorizontal data-icon="inline-start" />
            {extraCount > 0 ? `Filters · ${extraCount}` : "Filters"}
          </Button>
        </div>
      </div>

      <div className="-mx-4 flex gap-1.5 overflow-x-auto px-4 pb-1 md:mx-0 md:flex-wrap md:px-0">
        <button
          type="button"
          aria-pressed={filter.paidBy.length === 0}
          onClick={() => apply({ paidBy: [] })}
          className={cn(chip(filter.paidBy.length === 0), "px-3")}
        >
          Anyone
        </button>
        {people.map((person) => {
          const active = filter.paidBy.includes(person.userId)
          return (
            <button
              key={person.userId}
              type="button"
              aria-pressed={active}
              onClick={() =>
                apply({
                  paidBy: active
                    ? filter.paidBy.filter((id) => id !== person.userId)
                    : [...filter.paidBy, person.userId],
                })
              }
              className={cn(chip(active), "pr-3 pl-1.5")}
            >
              <MemberAvatar
                member={person}
                className="size-6 text-foreground"
              />
              {person.userId === viewerId ? "You" : person.name}
            </button>
          )
        })}
      </div>

      {open ? (
        <div
          id="more-expense-filters"
          className="mt-3 grid grid-cols-2 gap-3 rounded-2xl border bg-card p-4 sm:grid-cols-4"
        >
          <div className="min-w-0 space-y-1.5">
            <Label htmlFor="filter-added-by">Added by</Label>
            <NativeSelect
              id="filter-added-by"
              className="w-full"
              value={filter.addedBy ?? ""}
              onChange={(event) =>
                apply({ addedBy: event.target.value || null })
              }
            >
              <NativeSelectOption value="">Anyone</NativeSelectOption>
              {people.map((person) => (
                <NativeSelectOption key={person.userId} value={person.userId}>
                  {person.userId === viewerId ? "You" : person.name}
                </NativeSelectOption>
              ))}
            </NativeSelect>
          </div>
          <div className="min-w-0 space-y-1.5">
            <Label htmlFor="filter-category">Category</Label>
            <NativeSelect
              id="filter-category"
              className="w-full"
              value={filter.categoryId ?? ""}
              onChange={(event) =>
                apply({ categoryId: event.target.value || null })
              }
            >
              <NativeSelectOption value="">All</NativeSelectOption>
              {categories.map((category) => (
                <NativeSelectOption key={category.id} value={category.id}>
                  {category.label}
                </NativeSelectOption>
              ))}
            </NativeSelect>
          </div>
          <div className="min-w-0 space-y-1.5">
            <Label htmlFor="filter-from">From</Label>
            <Input
              id="filter-from"
              type="date"
              value={filter.from ?? ""}
              max={filter.to ?? undefined}
              onChange={(event) => apply({ from: event.target.value || null })}
            />
          </div>
          <div className="min-w-0 space-y-1.5">
            <Label htmlFor="filter-to">To</Label>
            <Input
              id="filter-to"
              type="date"
              value={filter.to ?? ""}
              min={filter.from ?? undefined}
              onChange={(event) => apply({ to: event.target.value || null })}
            />
          </div>
        </div>
      ) : null}
    </section>
  )
}
