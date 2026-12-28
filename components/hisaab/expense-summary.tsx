import { Money } from "@/components/hisaab/money"
import { cn } from "@/lib/utils"

/// The totals for whatever the list below is showing. The balance is the
/// exception: it covers the whole group, payments included, because a balance
/// for part of a ledger is not a number anyone can settle.
export function ExpenseSummary({
  subject,
  currency,
  count,
  totalMinor,
  paidMinor,
  shareMinor,
  netMinor,
}: {
  /// Whose figures these are: the viewer, one named person, or several.
  subject: { kind: "you" } | { kind: "one"; name: string } | { kind: "many" }
  currency: string
  count: number
  totalMinor: number
  paidMinor: number
  shareMinor: number
  netMinor: number
}) {
  const who =
    subject.kind === "you"
      ? "You"
      : subject.kind === "one"
        ? subject.name
        : "They"
  const whose =
    subject.kind === "you"
      ? "Your"
      : subject.kind === "one"
        ? `${subject.name}’s`
        : "Their"
  const singular = subject.kind === "one"

  const stats = [
    {
      label: `Total · ${count} expense${count === 1 ? "" : "s"}`,
      minor: totalMinor,
    },
    { label: `${who} paid`, minor: paidMinor },
    { label: `${whose} share`, minor: shareMinor },
    {
      label:
        netMinor > 0
          ? `${who} ${singular ? "is" : "are"} owed overall`
          : netMinor < 0
            ? `${who} ${singular ? "owes" : "owe"} overall`
            : `${whose} balance`,
      minor: Math.abs(netMinor),
      tone:
        netMinor > 0
          ? "text-positive"
          : netMinor < 0
            ? "text-negative"
            : "text-settled",
    },
  ]

  return (
    // The gap shows the container's border colour, which draws the rules
    // between cells whichever way the grid wraps.
    <dl className="grid grid-cols-2 gap-px overflow-hidden rounded-2xl border bg-border sm:grid-cols-4">
      {stats.map((stat) => (
        <div
          key={stat.label}
          className="flex min-w-0 flex-col justify-between bg-card px-4 py-3"
        >
          <dt className="text-xs text-muted-foreground">{stat.label}</dt>
          <dd className="mt-0.5">
            <Money
              minor={stat.minor}
              currency={currency}
              className={cn(
                "text-base font-semibold wrap-anywhere sm:text-lg",
                stat.tone
              )}
            />
          </dd>
        </div>
      ))}
    </dl>
  )
}
