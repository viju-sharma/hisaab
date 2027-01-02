/// How long a hold-to-confirm has to be held. Long enough that a stray tap
/// cannot do it, short enough that it does not feel like a punishment.
export const HOLD_MS = 900

export function holdProgress(startedAt: number, now: number): number {
  return Math.min(1, Math.max(0, (now - startedAt) / HOLD_MS))
}

export function holdOutcome(
  startedAt: number,
  releasedAt: number
): "fire" | "cancel" {
  return releasedAt - startedAt >= HOLD_MS ? "fire" : "cancel"
}
