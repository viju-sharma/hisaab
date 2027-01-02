import { readdirSync, readFileSync, statSync } from "node:fs"
import { join, relative } from "node:path"

import { describe, expect, it } from "vitest"

/// The look rests on four text sizes. A fifth one creeping in is how a
/// hierarchy turns back into noise, so this fails instead of asking nicely.
const ROOT = join(__dirname, "..")

/// Generated images are drawn at poster scale, and the avatar and mark size
/// their initials from their own box.
const EXEMPT = [
  "app/opengraph-image.tsx",
  "app/twitter-image.tsx",
  "app/icons/",
  "components/hisaab/member-avatar.tsx",
  "components/hisaab/group-mark.tsx",
]

const BANNED = [
  /\btext-(base|lg|2xl|3xl|5xl|6xl|7xl|8xl|9xl)\b/,
  /\btext-\[[0-9.]+(px|rem|em)\]/,
  /\blabel-mono\b/,
  /\bfont-mono\b/,
]

function walk(dir: string, out: string[] = []): string[] {
  for (const name of readdirSync(dir)) {
    const path = join(dir, name)
    if (statSync(path).isDirectory()) walk(path, out)
    else if (path.endsWith(".tsx")) out.push(path)
  }
  return out
}

describe("design rules", () => {
  it("uses only the four text sizes", () => {
    const offenders: string[] = []
    for (const dir of ["app", "components"]) {
      for (const file of walk(join(ROOT, dir))) {
        const rel = relative(ROOT, file)
        if (EXEMPT.some((prefix) => rel.startsWith(prefix))) continue
        readFileSync(file, "utf8")
          .split("\n")
          .forEach((line, index) => {
            for (const rule of BANNED) {
              const match = line.match(rule)
              if (match) offenders.push(`${rel}:${index + 1} ${match[0]}`)
            }
          })
      }
    }
    expect(offenders).toEqual([])
  })

  it("defines the four sizes as 12/16, 14/24, 20/32 and 40/48", () => {
    const css = readFileSync(join(ROOT, "app/globals.css"), "utf8")
    for (const line of [
      "--text-xs: 0.75rem;",
      "--text-xs--line-height: 1rem;",
      "--text-sm: 0.875rem;",
      "--text-sm--line-height: 1.5rem;",
      "--text-xl: 1.25rem;",
      "--text-xl--line-height: 2rem;",
      "--text-4xl: 2.5rem;",
      "--text-4xl--line-height: 3rem;",
    ]) {
      expect(css).toContain(line)
    }
  })
})
