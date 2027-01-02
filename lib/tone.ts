/// Which way the money points. Drives the glow in a balance card and the word
/// beside it.
export type Tone = "owed" | "owe" | "settled"

export function toneOf(minor: number): Tone {
  if (minor > 0) return "owed"
  if (minor < 0) return "owe"
  return "settled"
}
