/// Where the phone answers back. Four feelings, and no more: a vocabulary this
/// small is one people can learn without being told.
export type Haptic = "tick" | "press" | "confirm" | "reject"

export const HAPTIC_PATTERNS: Record<Haptic, number | number[]> = {
  tick: 8,
  press: 6,
  confirm: [12, 40, 24],
  reject: [30, 40, 30],
}

/// Safari on iPhone and every desktop browser have no vibration, so this is a
/// courtesy where it exists and silence where it does not. It must never throw:
/// it is called from the middle of saving money.
export function haptic(kind: Haptic): void {
  try {
    const nav = (globalThis as { navigator?: Navigator }).navigator
    if (nav && typeof nav.vibrate === "function") {
      nav.vibrate(HAPTIC_PATTERNS[kind])
    }
  } catch {
    // Some browsers throw when vibration is blocked by policy.
  }
}
