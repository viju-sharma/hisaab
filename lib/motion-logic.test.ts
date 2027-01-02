import { afterEach, describe, expect, it, vi } from "vitest"

import { haptic } from "./haptics"
import { HOLD_MS, holdOutcome, holdProgress } from "./hold"
import { splitForRoll } from "./roll"
import { toneOf } from "./tone"

describe("splitForRoll", () => {
  it("separates digits from the characters that stand still", () => {
    expect(splitForRoll("₹9,300.00").map((cell) => cell.digit)).toEqual([
      null, 9, null, 3, 0, 0, null, 0, 0,
    ])
  })

  it("keeps the right-hand columns when the number gets shorter", () => {
    const long = splitForRoll("₹9,300.00").slice(-3)
    const short = splitForRoll("₹0.00").slice(-3)
    expect(short.map((cell) => cell.key)).toEqual(long.map((cell) => cell.key))
  })

  it("gives every cell a unique key", () => {
    const keys = splitForRoll("₹12,480.50").map((cell) => cell.key)
    expect(new Set(keys).size).toBe(keys.length)
  })

  it("leaves signs, codes and suffixes alone, in order", () => {
    const cells = splitForRoll("-US$1.2k")
    expect(cells.map((cell) => cell.char).join("")).toBe("-US$1.2k")
    expect(
      cells.filter((cell) => cell.digit === null).map((cell) => cell.char)
    ).toEqual(["-", "U", "S", "$", ".", "k"])
  })
})

describe("toneOf", () => {
  it("follows the sign", () => {
    expect(toneOf(1)).toBe("owed")
    expect(toneOf(-1)).toBe("owe")
    expect(toneOf(0)).toBe("settled")
  })
})

describe("hold", () => {
  it("fires only at the full duration", () => {
    expect(holdOutcome(0, HOLD_MS - 1)).toBe("cancel")
    expect(holdOutcome(0, HOLD_MS)).toBe("fire")
  })

  it("reports progress clamped between 0 and 1", () => {
    expect(holdProgress(0, 450)).toBe(0.5)
    expect(holdProgress(100, 0)).toBe(0)
    expect(holdProgress(0, 5000)).toBe(1)
  })
})

describe("haptic", () => {
  afterEach(() => vi.unstubAllGlobals())

  it("does nothing, quietly, where there is no vibration", () => {
    vi.stubGlobal("navigator", undefined)
    expect(() => haptic("tick")).not.toThrow()
    vi.stubGlobal("navigator", {})
    expect(() => haptic("confirm")).not.toThrow()
  })

  it("vibrates with the pattern for the feeling", () => {
    const vibrate = vi.fn()
    vi.stubGlobal("navigator", { vibrate })
    haptic("tick")
    expect(vibrate).toHaveBeenCalledWith(8)
  })

  it("swallows a browser that refuses", () => {
    vi.stubGlobal("navigator", {
      vibrate: () => {
        throw new Error("blocked")
      },
    })
    expect(() => haptic("reject")).not.toThrow()
  })
})
