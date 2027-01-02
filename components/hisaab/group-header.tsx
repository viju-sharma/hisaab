"use client"

import { useEffect, useRef } from "react"
import Link from "next/link"
import { usePathname } from "next/navigation"
import { Settings } from "lucide-react"

import { GroupMark } from "@/components/hisaab/group-mark"
import { BalanceAmount, balanceLabel } from "@/components/hisaab/money"
import { MemberStack } from "@/components/hisaab/member-avatar"
import { Glide } from "@/components/motion/glide"
import { LitCard, LitState } from "@/components/motion/lit-card"
import { RollingMoney } from "@/components/motion/rolling-money"
import { Shared, sharedName } from "@/components/motion/shared"
import { Button } from "@/components/ui/button"
import { haptic } from "@/lib/haptics"
import { toneOf } from "@/lib/tone"
import { cn } from "@/lib/utils"

type Group = {
  id: string
  name: string
  colorKey: string
  currency: string
  archivedAt: Date | null
  members: { userId: string; name: string; imageUrl: string | null }[]
}

/// Sticky on mobile: scrolling a long expense list should never lose sight of
/// what you owe, since that is the number the screen exists to answer. The
/// offset is the app bar's height in app-shell.tsx, inset included.
export function GroupHeader({
  group,
  myNetMinor,
}: {
  group: Group
  myNetMinor: number
}) {
  const pathname = usePathname()
  const base = `/groups/${group.id}`

  // On a phone the later tabs start off screen; the open one is brought in.
  const nav = useRef<HTMLElement>(null)
  useEffect(() => {
    const row = nav.current
    const tab = row?.querySelector<HTMLElement>("[aria-current=page]")
    if (row && tab)
      row.scrollLeft = tab.offsetLeft - (row.clientWidth - tab.offsetWidth) / 2
  }, [pathname])

  const tabs = [
    { href: base, label: "Expenses" },
    { href: `${base}/balances`, label: "Balances" },
    { href: `${base}/insights`, label: "Insights" },
    { href: `${base}/recurring`, label: "Recurring" },
    { href: `${base}/activity`, label: "Activity" },
  ]

  const onExpenses = pathname === base

  return (
    <>
      <div className="sticky top-[calc(3.5rem+env(safe-area-inset-top,0px))] z-20 -mx-4 mb-4 border-b bg-[var(--glass-bar)] px-4 pt-4 backdrop-blur-xl backdrop-saturate-150 md:static md:top-auto md:mx-0 md:border-b-0 md:bg-transparent md:px-0 md:pt-0 md:backdrop-blur-none">
        <div className="flex items-start justify-between gap-4">
          <div className="flex min-w-0 items-center gap-4">
            <Shared name={sharedName.groupMark(group.id)}>
              <GroupMark
                name={group.name}
                colorKey={group.colorKey}
                id={group.id}
                className="size-12"
              />
            </Shared>
            <div className="min-w-0">
              <Shared name={sharedName.groupName(group.id)}>
                <h1 className="w-fit max-w-full truncate text-xl font-semibold">
                  {group.name}
                </h1>
              </Shared>
              <p className="text-xs text-muted-foreground">
                {balanceLabel(myNetMinor)}{" "}
                {myNetMinor !== 0 ? (
                  <BalanceAmount
                    minor={myNetMinor}
                    currency={group.currency}
                    size="sm"
                    className="text-xs"
                  />
                ) : null}
              </p>
            </div>
          </div>

          <div className="flex shrink-0 items-center gap-2">
            <MemberStack members={group.members} className="hidden sm:flex" />
            <Button asChild variant="ghost" size="icon" aria-label="Group settings">
              <Link href={`${base}/settings`}>
                <Settings />
              </Link>
            </Button>
          </div>
        </div>

        {group.archivedAt ? (
          <p className="mt-4 rounded-lg bg-muted px-4 py-2 text-xs text-muted-foreground">
            This group is archived. It is read-only.
          </p>
        ) : null}

        <nav ref={nav} className="relative -mx-4 mt-4 flex gap-1 overflow-x-auto px-4 pb-2 md:mx-0 md:px-0">
          {tabs.map((tab) => {
            const active =
              tab.href === base
                ? pathname === base
                : pathname.startsWith(tab.href)
            return (
              <Link
                key={tab.href}
                href={tab.href}
                aria-current={active ? "page" : undefined}
                onClick={() => haptic("tick")}
                className={cn(
                  "relative isolate flex h-10 shrink-0 items-center rounded-full px-4 text-sm font-medium transition-colors duration-300",
                  active
                    ? "text-primary-foreground"
                    : "text-muted-foreground hover:text-foreground"
                )}
              >
                {active ? <Glide id={`group-tab-${group.id}`} /> : null}
                {tab.label}
              </Link>
            )
          })}
        </nav>
      </div>

      {/* The group's one lit card: where you stand in it. Only on the first
          tab, so the others open straight onto their own content. */}
      {onExpenses ? (
        <LitCard tone={toneOf(myNetMinor)} className="mb-8">
          <LitState>
            {myNetMinor > 0
              ? "You are owed"
              : myNetMinor < 0
                ? "You owe"
                : "All settled"}
          </LitState>
          <RollingMoney
            minor={Math.abs(myNetMinor)}
            currency={group.currency}
            className="mt-2 block text-4xl font-bold"
          />
          <div className="mt-6 flex items-center justify-between gap-4">
            <MemberStack members={group.members} />
            {myNetMinor !== 0 && !group.archivedAt ? (
              <Button asChild size="sm" variant="outline">
                <Link href={`${base}/balances`}>Settle up</Link>
              </Button>
            ) : null}
          </div>
        </LitCard>
      ) : null}
    </>
  )
}
