import { formatMoney } from "@/lib/money"
import { splitForRoll } from "@/lib/roll"
import { cn } from "@/lib/utils"

const DIGITS = [0, 1, 2, 3, 4, 5, 6, 7, 8, 9]

/// A headline amount whose digits roll into place, and roll again when the
/// value changes. For the one big number on a screen, not for every row: a
/// list of thirty rolling figures is a slot machine.
///
/// The real amount is in the markup twice — once for screen readers, once as
/// the resting position of each column — so nothing here depends on script
/// running to be correct.
export function RollingMoney({
  minor,
  currency = "INR",
  signed = false,
  compact = false,
  className,
}: {
  minor: number
  currency?: string
  signed?: boolean
  compact?: boolean
  className?: string
}) {
  const text = formatMoney(minor, currency, { signed, compact })
  const cells = splitForRoll(text)
  let column = 0

  return (
    <span data-slot="money" className={cn("tabular", className)}>
      <span className="sr-only">{text}</span>
      <span aria-hidden>
        {cells.map((cell) =>
          cell.digit === null ? (
            <span key={cell.key}>{cell.char}</span>
          ) : (
            <span key={cell.key} className="roll-dg">
              <span
                className="roll-col"
                style={
                  {
                    "--d": cell.digit,
                    "--n": column++,
                  } as React.CSSProperties
                }
              >
                {DIGITS.map((digit) => (
                  <span key={digit}>{digit}</span>
                ))}
              </span>
            </span>
          )
        )}
      </span>
    </span>
  )
}
