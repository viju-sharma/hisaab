export type RollCell = {
  char: string
  /// The digit to roll to, or null for a character that stands still.
  digit: number | null
  /// Stable across values. Counted from the right, so when ₹9,300.00 becomes
  /// ₹0.00 the paise and the last rupee keep their columns and roll, instead
  /// of every column being torn down and rebuilt.
  key: string
}

export function splitForRoll(text: string): RollCell[] {
  const chars = Array.from(text)
  let digits = 0
  let others = 0
  const cells: RollCell[] = new Array(chars.length)
  for (let index = chars.length - 1; index >= 0; index--) {
    const char = chars[index]
    const isDigit = char >= "0" && char <= "9"
    cells[index] = isDigit
      ? { char, digit: Number(char), key: `d${digits++}` }
      : { char, digit: null, key: `s${others++}` }
  }
  return cells
}
