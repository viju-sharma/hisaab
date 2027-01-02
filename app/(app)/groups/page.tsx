import type { Metadata } from "next"
import Link from "next/link"
import { Plus } from "lucide-react"

import { GroupMark } from "@/components/hisaab/group-mark"
import { BalancePill } from "@/components/hisaab/money"
import { MemberStack } from "@/components/hisaab/member-avatar"
import { PageHeader } from "@/components/hisaab/page-header"
import { Shared, sharedName } from "@/components/motion/shared"
import { Button } from "@/components/ui/button"
import { SectionHeading } from "@/components/hisaab/section-heading"
import {
  Empty,
  EmptyContent,
  EmptyDescription,
  EmptyHeader,
  EmptyTitle,
} from "@/components/ui/empty"
import { listGroupsForUser } from "@/server/queries/group"

export const metadata: Metadata = { title: "Groups" }

export default async function GroupsPage() {
  const groups = await listGroupsForUser()
  const active = groups.filter((group) => !group.archivedAt)
  const archived = groups.filter((group) => group.archivedAt)

  return (
    <>
      <PageHeader
        title="Groups"
        description="Every shared ledger you are part of."
        actions={
          <>
            <Button asChild size="sm" variant="outline">
              <Link href="/join">Join</Link>
            </Button>
            <Button asChild size="sm">
              <Link href="/groups/new">
                <Plus data-icon="inline-start" />
                New
              </Link>
            </Button>
          </>
        }
      />

      {active.length === 0 ? (
        <Empty className="rounded-2xl border border-dashed">
          <EmptyHeader>
            <EmptyTitle>Nothing shared yet</EmptyTitle>
            <EmptyDescription>
              Create a group, then share the code or link with whoever is
              splitting with you.
            </EmptyDescription>
          </EmptyHeader>
          <EmptyContent className="flex-row gap-2">
            <Button asChild size="sm">
              <Link href="/groups/new">Create a group</Link>
            </Button>
            <Button asChild size="sm" variant="outline">
              <Link href="/join">I have a code</Link>
            </Button>
          </EmptyContent>
        </Empty>
      ) : (
        <div className="grid gap-4 sm:grid-cols-2">
          {active.map((group, index) => (
            <Link
              key={group.id}
              href={`/groups/${group.id}`}
              style={{ "--stagger": index } as React.CSSProperties}
              className="animate-row-in layer flex flex-col gap-4 rounded-2xl p-4 transition-transform duration-300 active:scale-[0.98]"
            >
              <div className="flex items-start justify-between gap-2">
                <Shared name={sharedName.groupMark(group.id)}>
                  <GroupMark
                    name={group.name}
                    colorKey={group.colorKey}
                    id={group.id}
                  />
                </Shared>
                <BalancePill minor={group.myNetMinor} currency={group.currency} />
              </div>
              <div className="min-w-0">
                <Shared name={sharedName.groupName(group.id)}>
                  <p className="w-fit max-w-full truncate text-sm font-semibold">
                    {group.name}
                  </p>
                </Shared>
                <p className="text-xs text-muted-foreground">
                  {group.members.length}{" "}
                  {group.members.length === 1 ? "member" : "members"} ·{" "}
                  {group.expenseCount}{" "}
                  {group.expenseCount === 1 ? "expense" : "expenses"}
                </p>
              </div>
              <MemberStack members={group.members} />
            </Link>
          ))}
        </div>
      )}

      {archived.length > 0 ? (
        <section className="mt-8">
          <SectionHeading>Archived</SectionHeading>
          <ul className="layer divide-y overflow-hidden rounded-2xl">
            {archived.map((group) => (
              <li key={group.id}>
                <Link
                  href={`/groups/${group.id}`}
                  className="flex items-center gap-4 p-4 text-sm text-muted-foreground transition-colors hover:bg-accent"
                >
                  <GroupMark
                    name={group.name}
                    colorKey={group.colorKey}
                    id={group.id}
                    className="size-8 rounded-md"
                  />
                  <span className="truncate">{group.name}</span>
                </Link>
              </li>
            ))}
          </ul>
        </section>
      ) : null}
    </>
  )
}
