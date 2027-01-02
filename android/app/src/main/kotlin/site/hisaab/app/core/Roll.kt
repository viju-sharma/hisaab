package site.hisaab.app.core

/**
 * One character of an amount that rolls. [digit] is null for anything that stands still (the
 * currency sign, commas, the point). [key] names the column.
 */
data class RollCell(val char: Char, val digit: Int?, val key: String)

/**
 * Columns are named from the right, digits and the rest counted apart: the paise keep their names
 * when the rupees gain or lose a digit, and a shorter amount simply has fewer columns, so none is
 * left behind showing an old figure.
 */
fun splitForRoll(text: String): List<RollCell> {
  var digits = 0
  var others = 0
  return text.reversed().map { char ->
    if (char in '0'..'9') RollCell(char, char - '0', "d${digits++}") else RollCell(char, null, "s${others++}")
  }.asReversed()
}
