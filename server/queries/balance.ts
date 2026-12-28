import "server-only"

import { getOrCreateUser } from "@/lib/auth"
import { requireGroupMember } from "@/lib/authz"
import { netBalances, pairwiseBalances, simplifyDebts } from "@/lib/balance"
import { db } from "@/lib/db"
import { toDateOrNull } from "@/lib/db-time"

import { loadGroupLedger, loadGroupLedgers } from "./group"

export async function getGroupBalances(groupId: string) {
  const { user } = await requireGroupMember(groupId)

  const [group, members, ledger] = await Promise.all([
    db.orm.public.Group.where((group) => group.id.eq(groupId))
      .select("currency", "simplifyDebts", "name")
      .first(),
    db.orm.public.GroupMember.where((member) => member.groupId.eq(groupId))
      .where((member) => member.leftAt.isNull())
      .select("userId", "nickname")
      .include("user", (person) => person.select("name", "email", "imageUrl"))
      .all(),
    loadGroupLedger(groupId),
  ])

  // requireGroupMember already proved the row exists.
  if (!group) throw new Error(`Group ${groupId} disappeared mid-read.`)

  const nameOf = new Map(
    members.map((member) => [
      member.userId,
      member.nickname ?? member.user.name ?? member.user.email,
    ])
  )
  const avatarOf = new Map(
    members.map((member) => [member.userId, member.user.imageUrl])
  )

  const nets = netBalances(ledger)
  // Both views are computed: simplified for settling up, pairwise for "why do I
  // owe this?". The group's preference only decides which one leads.
  const pairwise = pairwiseBalances(ledger)
  const simplified = simplifyDebts(nets, pairwise)

  const decorate = (transfers: typeof simplified) =>
    transfers.map((transfer) => ({
      ...transfer,
      fromName: nameOf.get(transfer.fromUserId) ?? "Someone",
      toName: nameOf.get(transfer.toUserId) ?? "Someone",
      fromImageUrl: avatarOf.get(transfer.fromUserId) ?? null,
      toImageUrl: avatarOf.get(transfer.toUserId) ?? null,
    }))

  return {
    currency: group.currency,
    groupName: group.name,
    simplifyDebts: group.simplifyDebts,
    viewerId: user.id,
    balances: nets.map((entry) => ({
      ...entry,
      name: nameOf.get(entry.userId) ?? "Someone",
      imageUrl: avatarOf.get(entry.userId) ?? null,
    })),
    simplified: decorate(simplified),
    pairwise: decorate(pairwise),
  }
}

/// The home screen: one signed number per group, plus the totals across all of
/// them. Balances in different currencies are kept apart rather than summed.
export async function getDashboard() {
  const user = await getOrCreateUser()

  const memberships = await db.orm.public.GroupMember.where((member) =>
    member.userId.eq(user.id)
  )
    .where((member) => member.leftAt.isNull())
    .select("groupId")
    .all()

  const groupIds = memberships.map((membership) => membership.groupId)

  // The ORM has no predicate across a to-one relation, so `deletedAt` is
  // applied on the Group query rather than through the membership.
  const rows = groupIds.length
    ? await db.orm.public.Group.where((group) => group.id.in(groupIds))
        .where((group) => group.deletedAt.isNull())
        .select("id", "name", "emoji", "colorKey", "currency", "archivedAt")
        .all()
    : []

  const ledgers = await loadGroupLedgers(rows.map((group) => group.id))
  const groups = rows.map((group) => {
    const ledger = ledgers.get(group.id)!
    const net =
      netBalances(ledger).find((entry) => entry.userId === user.id)?.netMinor ??
      0
    return {
      ...group,
      archivedAt: toDateOrNull(group.archivedAt),
      netMinor: net,
    }
  })

  const totals = new Map<string, { owedToMe: number; iOwe: number }>()
  for (const group of groups) {
    if (group.archivedAt) continue
    const bucket = totals.get(group.currency) ?? { owedToMe: 0, iOwe: 0 }
    if (group.netMinor > 0) bucket.owedToMe += group.netMinor
    else bucket.iOwe += -group.netMinor
    totals.set(group.currency, bucket)
  }

  return {
    viewerId: user.id,
    viewerName: user.name,
    groups: groups.sort((a, b) => Math.abs(b.netMinor) - Math.abs(a.netMinor)),
    totals: [...totals.entries()].map(([currency, bucket]) => ({
      currency,
      ...bucket,
      netMinor: bucket.owedToMe - bucket.iOwe,
    })),
  }
}

/// Who the viewer is up or down with, across every live group. Each group
/// contributes the transfers its own setting would show, so the figures here
/// are the ones on that group's Balances page. Currencies are never mixed.
export async function listPeople() {
  const user = await getOrCreateUser()

  const memberships = await db.orm.public.GroupMember.where((member) =>
    member.userId.eq(user.id)
  )
    .where((member) => member.leftAt.isNull())
    .select("groupId")
    .all()
  if (memberships.length === 0) return []

  const groups = await db.orm.public.Group.where((group) =>
    group.id.in(memberships.map((membership) => membership.groupId))
  )
    .where((group) => group.deletedAt.isNull())
    .where((group) => group.archivedAt.isNull())
    .select("id", "name", "colorKey", "currency", "simplifyDebts")
    .include("members", (member) =>
      member
        .where((entry) => entry.leftAt.isNull())
        .select("userId")
        .include("user", (person) => person.select("name", "email", "imageUrl"))
    )
    .all()

  const ledgers = await loadGroupLedgers(groups.map((group) => group.id))
  type Person = {
    userId: string
    name: string
    imageUrl: string | null
    groups: {
      groupId: string
      name: string
      colorKey: string
      currency: string
      /// Positive: they owe the viewer.
      netMinor: number
    }[]
  }
  const people = new Map<string, Person>()

  for (const group of groups) {
    const ledger = ledgers.get(group.id)!
    const transfers = group.simplifyDebts
      ? simplifyDebts(netBalances(ledger), pairwiseBalances(ledger))
      : pairwiseBalances(ledger)

    for (const member of group.members) {
      if (member.userId === user.id) continue
      const netMinor = transfers.reduce((sum, transfer) => {
        if (
          transfer.fromUserId === member.userId &&
          transfer.toUserId === user.id
        )
          return sum + transfer.amountMinor
        if (
          transfer.toUserId === member.userId &&
          transfer.fromUserId === user.id
        )
          return sum - transfer.amountMinor
        return sum
      }, 0)

      const person = people.get(member.userId) ?? {
        userId: member.userId,
        name: member.user.name ?? member.user.email,
        imageUrl: member.user.imageUrl,
        groups: [],
      }
      person.groups.push({
        groupId: group.id,
        name: group.name,
        colorKey: group.colorKey,
        currency: group.currency,
        netMinor,
      })
      people.set(member.userId, person)
    }
  }

  return [...people.values()].sort((a, b) => a.name.localeCompare(b.name))
}
