import { groupColorFor, groupMonogram } from "@/lib/group-colors"
import { cn } from "@/lib/utils"

/// A group's identity: two letters on a colour. Replaces the emoji tile, which
/// read as decoration rather than as a label and never scanned well in a
/// column of similar-looking rows.
export function GroupMark({
  name,
  colorKey,
  id,
  className,
}: {
  name: string
  colorKey?: string | null
  id: string
  className?: string
}) {
  const color = groupColorFor(colorKey, id)

  return (
    <span
      aria-hidden
      // A tint of the colour with the colour itself as ink, pulled toward the
      // text colour so it stays readable on either theme. A solid tile of
      // every group's colour down a list was the loudest thing on the page.
      style={{
        background: `color-mix(in oklab, ${color.bg} 18%, transparent)`,
        color: `color-mix(in oklab, ${color.bg} 45%, var(--foreground))`,
      }}
      className={cn(
        "flex size-10 shrink-0 items-center justify-center rounded-lg text-xs font-semibold tabular-nums",
        className
      )}
    >
      {groupMonogram(name)}
    </span>
  )
}
