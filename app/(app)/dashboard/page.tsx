import type { Metadata } from "next"
import Link from "next/link"
import { Plus } from "lucide-react"

import { GroupMark } from "@/components/hisaab/group-mark"
import { BalanceAmount, BalancePill, Money } from "@/components/hisaab/money"
import { PageHeader } from "@/components/hisaab/page-header"
import { SectionHeading } from "@/components/hisaab/section-heading"
import { LitCard, LitState } from "@/components/motion/lit-card"
import { RollingMoney } from "@/components/motion/rolling-money"
import { Shared, sharedName } from "@/components/motion/shared"
import { Button } from "@/components/ui/button"
import {
  Empty,
  EmptyContent,
  EmptyDescription,
  EmptyHeader,
  EmptyTitle,
} from "@/components/ui/empty"
import { toneOf } from "@/lib/tone"
import { getDashboard } from "@/server/queries/balance"

export const metadata: Metadata = { title: "Home" }

export default async function DashboardPage() {
  const { groups, totals, viewerName } = await getDashboard()
  const active = groups.filter((group) => !group.archivedAt)
  const primary = totals[0]

  return (
    <>
      <PageHeader
        title={viewerName ? `Namaste, ${viewerName.split(" ")[0]}` : "Your balances"}
        description="Everything you owe and everything you are owed, across every group."
        actions={
          <Button asChild size="sm">
            <Link href="/groups/new">
              <Plus data-icon="inline-start" />
              New group
            </Link>
          </Button>
        }
      />

      {/* The headline number first: most visits are to answer "am I up or
          down?". It is the one lit card on the page, and the light follows
          the answer. */}
      <LitCard tone={toneOf(primary?.netMinor ?? 0)}>
        {primary ? (
          <>
            <LitState>
              {primary.netMinor > 0
                ? "You are owed"
                : primary.netMinor < 0
                  ? "You owe"
                  : "All settled"}
            </LitState>
            <RollingMoney
              minor={Math.abs(primary.netMinor)}
              currency={primary.currency}
              className="mt-2 block text-4xl font-bold"
            />
            {/* The two halves of the headline figure, given equal weight so
                the split between them is readable at a glance. */}
            <div className="mt-6 grid grid-cols-2 gap-2">
              <div className="chip min-w-0 rounded-lg px-4 py-2">
                <p className="text-xs text-muted-foreground">Owed to you</p>
                <Money
                  minor={primary.owedToMe}
                  currency={primary.currency}
                  className="block truncate text-sm font-semibold text-positive"
                />
              </div>
              <div className="chip min-w-0 rounded-lg px-4 py-2">
                <p className="text-xs text-muted-foreground">You owe</p>
                <Money
                  minor={primary.iOwe}
                  currency={primary.currency}
                  className="block truncate text-sm font-semibold text-negative"
                />
              </div>
            </div>
          </>
        ) : (
          <p className="text-sm text-muted-foreground">
            Nothing to settle yet. Add an expense to get started.
          </p>
        )}

        {totals.length > 1 ? (
          <div className="mt-4 flex flex-wrap gap-2">
            {/* Currencies are never added together — each one keeps its own line. */}
            {totals.slice(1).map((total) => (
              <span
                key={total.currency}
                className="chip rounded-full px-4 py-2 text-xs text-muted-foreground"
              >
                {total.currency}{" "}
                <BalanceAmount
                  minor={total.netMinor}
                  currency={total.currency}
                  size="sm"
                  className="text-xs"
                />
              </span>
            ))}
          </div>
        ) : null}
      </LitCard>

      <section className="mt-8">
        <SectionHeading>Groups</SectionHeading>

        {active.length === 0 ? (
          <Empty className="rounded-2xl border border-dashed">
            <EmptyHeader>
              <EmptyTitle>No groups yet</EmptyTitle>
              <EmptyDescription>
                Create one for your flat, your next trip, or just you and a
                friend.
              </EmptyDescription>
            </EmptyHeader>
            <EmptyContent>
              <Button asChild size="sm">
                <Link href="/groups/new">Create a group</Link>
              </Button>
            </EmptyContent>
          </Empty>
        ) : (
          <ul className="layer divide-y overflow-hidden rounded-2xl">
            {active.map((group, index) => (
              <li key={group.id} style={{ "--stagger": index } as React.CSSProperties}>
                <Link
                  href={`/groups/${group.id}`}
                  className="animate-row-in flex items-center gap-4 p-4 transition-colors hover:bg-accent active:bg-accent"
                >
                  <Shared name={sharedName.groupMark(group.id)}>
                    <GroupMark
                      name={group.name}
                      colorKey={group.colorKey}
                      id={group.id}
                    />
                  </Shared>
                  <span className="min-w-0 flex-1">
                    <Shared name={sharedName.groupName(group.id)}>
                      <span className="block w-fit max-w-full truncate text-sm font-semibold">
                        {group.name}
                      </span>
                    </Shared>
                  </span>
                  <span className="shrink-0 text-right">
                    <BalancePill
                      minor={group.netMinor}
                      currency={group.currency}
                      className="block"
                    />
                    {group.netMinor !== 0 ? (
                      <span className="block text-xs text-muted-foreground">
                        {group.netMinor > 0 ? "owed to you" : "you owe"}
                      </span>
                    ) : null}
                  </span>
                </Link>
              </li>
            ))}
          </ul>
        )}
      </section>
    </>
  )
}
