"use client"

import { useState } from "react"
import { Search, SlidersHorizontal, X } from "lucide-react"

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
  datePresets,
  isFiltered,
} from "@/lib/expense-filter"
import { cn } from "@/lib/utils"

/// Who paid leads, because it is the question people ask of a shared ledger.
/// Everything else sits behind one button so the list keeps the screen.
export function ExpenseFilters({
  filter,
  onChange,
  people,
  categories,
  viewerId,
}: {
  filter: ExpenseFilter
  onChange: (next: ExpenseFilter) => void
  people: MemberLike[]
  categories: { id: string; label: string }[]
  viewerId: string
}) {
  const extraCount = [
    filter.addedBy,
    filter.categoryId,
    filter.mine,
    filter.from ?? filter.to,
  ].filter(Boolean).length
  const [open, setOpen] = useState(extraCount > 0)

  const apply = (change: Partial<ExpenseFilter>) =>
    onChange({ ...filter, ...change })

  // The box keeps its own text, spaces included; the filter gets it trimmed.
  const [text, setText] = useState(filter.text)
  const [seenText, setSeenText] = useState(filter.text)
  if (seenText !== filter.text) {
    // Cleared from outside, by leaving for the unfiltered list.
    setSeenText(filter.text)
    if (filter.text === "") setText("")
  }
  const search = (value: string) => {
    setText(value)
    apply({ text: value.trim() })
  }

  const chip = (active: boolean) =>
    cn(
      "flex shrink-0 items-center gap-2 rounded-full border py-1.5 text-sm transition-colors",
      active
        ? "border-foreground bg-foreground text-background"
        : "text-muted-foreground hover:border-foreground/30 hover:text-foreground"
    )

  return (
    <section aria-label="Filter expenses">
      <div className="flex items-center justify-between gap-3 pb-2">
        <div className="relative min-w-0 flex-1">
          <Search
            aria-hidden
            className="pointer-events-none absolute top-1/2 left-3 size-4 -translate-y-1/2 text-muted-foreground"
          />
          <Input
            type="search"
            aria-label="Search expenses"
            placeholder="Search"
            maxLength={60}
            value={text}
            onChange={(event) => search(event.target.value)}
            className="pl-9"
          />
        </div>
        <div className="flex shrink-0 items-center gap-1">
          {isFiltered(filter) ? (
            <Button
              variant="ghost"
              size="sm"
              onClick={() => {
                setText("")
                apply({
                  text: "",
                  mine: false,
                  paidBy: [],
                  addedBy: null,
                  categoryId: null,
                  from: null,
                  to: null,
                })
              }}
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

      <div
        role="group"
        aria-label="Paid by"
        className="-mx-4 flex gap-1.5 overflow-x-auto px-4 pb-1 md:mx-0 md:flex-wrap md:px-0"
      >
        <span className="shrink-0 self-center pr-1 text-xs text-muted-foreground">
          Paid by
        </span>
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
              <span className="max-w-36 truncate">
                {person.userId === viewerId ? "You" : person.name}
              </span>
            </button>
          )
        })}
      </div>

      {open ? (
        <div
          id="more-expense-filters"
          className="mt-3 grid animate-in grid-cols-2 gap-3 rounded-2xl border bg-card p-4 duration-200 fade-in slide-in-from-top-1 sm:grid-cols-4"
        >
          <div
            role="group"
            aria-label="Quick choices"
            className="col-span-full flex flex-wrap gap-1.5"
          >
            <button
              type="button"
              aria-pressed={filter.mine}
              onClick={() => apply({ mine: !filter.mine })}
              className={cn(chip(filter.mine), "px-3")}
            >
              Involving you
            </button>
            {datePresets(new Date())
              .slice(1)
              .map(({ label, from, to }) => {
                const active = filter.from === from && filter.to === to
                return (
                  <button
                    key={label}
                    type="button"
                    aria-pressed={active}
                    onClick={() =>
                      apply(active ? { from: null, to: null } : { from, to })
                    }
                    className={cn(chip(active), "px-3")}
                  >
                    {label}
                  </button>
                )
              })}
          </div>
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
