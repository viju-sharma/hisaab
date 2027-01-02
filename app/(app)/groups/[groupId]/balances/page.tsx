import { MemberAvatar } from "@/components/hisaab/member-avatar"
import { Money, BalanceAmount } from "@/components/hisaab/money"
import { SettleUpButton } from "@/components/hisaab/settle-up"
import { SectionHeading } from "@/components/hisaab/section-heading"
import { LitCard, LitState } from "@/components/motion/lit-card"
import { RollingMoney } from "@/components/motion/rolling-money"
import { TiltRow } from "@/components/motion/tilt-row"
import { toneOf } from "@/lib/tone"
import { getGroupBalances } from "@/server/queries/balance"

export default async function GroupBalancesPage({
  params,
}: {
  params: Promise<{ groupId: string }>
}) {
  const { groupId } = await params
  const data = await getGroupBalances(groupId)

  // The group's preference decides which view leads, but both are always
  // available: simplified answers "what do I pay?", pairwise answers "why?".
  const lead = data.simplifyDebts ? data.simplified : data.pairwise
  const alternate = data.simplifyDebts ? data.pairwise : data.simplified
  const alternateLabel = data.simplifyDebts
    ? "Who spent with whom"
    : "Fewest payments"

  // With nothing to simplify the two lists match; showing both reads as twice
  // the debts.
  const sameDebts =
    lead.length === alternate.length &&
    lead.every((one) =>
      alternate.some(
        (other) =>
          other.fromUserId === one.fromUserId &&
          other.toUserId === one.toUserId &&
          other.amountMinor === one.amountMinor
      )
    )

  const myNet =
    data.balances.find((entry) => entry.userId === data.viewerId)?.netMinor ??
    0

  return (
    <div className="space-y-8 pb-8">
      <LitCard tone={toneOf(myNet)}>
        <LitState>
          {myNet > 0 ? "You are owed" : myNet < 0 ? "You owe" : "All settled"}
        </LitState>
        <RollingMoney
          minor={Math.abs(myNet)}
          currency={data.currency}
          className="mt-2 block text-4xl font-bold"
        />
      </LitCard>

      <section>
        <SectionHeading>
          {data.simplifyDebts && !sameDebts
            ? "Settle up in the fewest payments"
            : "Who owes whom"}
        </SectionHeading>

        {lead.length === 0 ? (
          <p className="rounded-2xl border border-dashed p-8 text-center text-sm text-muted-foreground">
            Everyone is square. Nothing to settle.
          </p>
        ) : (
          <ul className="layer divide-y overflow-hidden rounded-2xl">
            {lead.map((transfer, index) => (
              <li
                key={`${transfer.fromUserId}-${transfer.toUserId}`}
                style={{ "--stagger": index } as React.CSSProperties}
                className="animate-row-in flex items-center gap-4 p-4"
              >
                <MemberAvatar
                  member={{
                    userId: transfer.fromUserId,
                    name: transfer.fromName,
                    imageUrl: transfer.fromImageUrl,
                  }}
                />
                {/* On a phone the amount drops under the names: side by side,
                    an amount and a button leave a long name nowhere to go. */}
                <div className="flex min-w-0 flex-1 flex-col text-sm sm:flex-row sm:items-center sm:gap-4">
                  <span className="min-w-0 sm:flex-1">
                    <span className="line-clamp-2 font-semibold wrap-anywhere">
                      {transfer.fromUserId === data.viewerId
                        ? "You"
                        : transfer.fromName}
                    </span>
                    <span className="line-clamp-2 wrap-anywhere text-muted-foreground">
                      {transfer.fromUserId === data.viewerId ? "owe" : "owes"}{" "}
                      {transfer.toUserId === data.viewerId
                        ? "you"
                        : transfer.toName}
                    </span>
                  </span>

                  <span className="shrink-0 font-semibold">
                    <Money
                      minor={transfer.amountMinor}
                      currency={data.currency}
                    />
                  </span>
                </div>

                <SettleUpButton
                  groupId={groupId}
                  currency={data.currency}
                  fromUserId={transfer.fromUserId}
                  toUserId={transfer.toUserId}
                  fromName={transfer.fromName}
                  toName={transfer.toName}
                  suggestedMinor={transfer.amountMinor}
                />
              </li>
            ))}
          </ul>
        )}
      </section>

      <section>
        <SectionHeading>Everyone</SectionHeading>
        {/* A sideways row of cards rather than a second list: it is a glance
            at everyone, and the cards lean with the flick. */}
        <TiltRow className="-mx-4 px-4 pb-2 md:mx-0 md:px-0">
          {data.balances.map((entry) => (
            <div
              key={entry.userId}
              className="layer w-32 shrink-0 rounded-2xl p-4"
            >
              <MemberAvatar member={entry} className="size-10" />
              <p className="mt-2 truncate text-sm font-semibold">
                {entry.userId === data.viewerId ? "You" : entry.name}
              </p>
              <p className="truncate text-xs text-muted-foreground">
                {entry.netMinor > 0
                  ? "is owed"
                  : entry.netMinor < 0
                    ? "owes"
                    : "settled"}{" "}
                {entry.netMinor !== 0 ? (
                  <BalanceAmount
                    minor={entry.netMinor}
                    currency={data.currency}
                    size="sm"
                    className="text-xs"
                  />
                ) : null}
              </p>
            </div>
          ))}
        </TiltRow>
      </section>

      {alternate.length > 0 && !sameDebts ? (
        <section>
          <SectionHeading>{alternateLabel}</SectionHeading>
          <ul className="divide-y overflow-hidden rounded-2xl border border-dashed">
            {alternate.map((transfer) => (
              <li
                key={`alt-${transfer.fromUserId}-${transfer.toUserId}`}
                className="flex items-center gap-2 px-4 py-2 text-sm text-muted-foreground"
              >
                <span className="min-w-0 flex-1 truncate">
                  {transfer.fromName} → {transfer.toName}
                </span>
                <Money minor={transfer.amountMinor} currency={data.currency} />
              </li>
            ))}
          </ul>
        </section>
      ) : null}
    </div>
  )
}
