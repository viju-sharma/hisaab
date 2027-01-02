import type { Tone } from "@/lib/tone"
import { cn } from "@/lib/utils"

/// A balance card: the only surface allowed to carry ambient light. The glow
/// sits inside the card, clipped by its corners, and its colour follows the
/// money — green when you are owed, coral when you owe, grey when settled.
/// Do not reach for this to make something else look important.
export function LitCard({
  tone,
  className,
  children,
  ...props
}: React.ComponentProps<"div"> & { tone: Tone }) {
  return (
    <div
      data-slot="lit-card"
      data-tone={tone}
      className={cn("lit rounded-3xl p-6", className)}
      {...props}
    >
      {children}
    </div>
  )
}

/// The coloured dot and word at the top of a lit card.
export function LitState({
  className,
  children,
}: {
  className?: string
  children: React.ReactNode
}) {
  return <p className={cn("lit-state eyebrow", className)}>{children}</p>
}
