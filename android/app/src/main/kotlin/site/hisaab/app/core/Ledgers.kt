package site.hisaab.app.core

import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZoneOffset
import site.hisaab.app.data.ExpenseRow
import site.hisaab.app.data.Ledger
import site.hisaab.app.data.Time

/** An expense's date is a calendar day stored as midnight UTC: the same day wherever it is read. */
fun Time.day(): LocalDate = atZone(ZoneOffset.UTC).toLocalDate()

/** Something that happened at a moment, on the reader's own calendar. */
fun Time.localDay(zone: ZoneId = ZoneId.systemDefault()): LocalDate = atZone(zone).toLocalDate()

/** The periods people ask for by name. Null at either end means no limit. */
enum class Period(val label: String) {
  Always("Any time"),
  ThisMonth("This month"),
  LastMonth("Last month"),
  ThreeMonths("Last 3 months"),
  ThisYear("This year");

  fun contains(day: LocalDate, today: LocalDate): Boolean {
    val month = YearMonth.from(today)
    val its = YearMonth.from(day)
    return when (this) {
      Always -> true
      ThisMonth -> its == month
      LastMonth -> its == month.minusMonths(1)
      ThreeMonths -> its in month.minusMonths(2)..month
      ThisYear -> day.year == today.year
    }
  }
}

data class LedgerFilter(
  val text: String = "",
  val payerId: String? = null,
  val categoryKey: String? = null,
  val onlyMine: Boolean = false,
  val period: Period = Period.Always,
) {
  /** Text is excluded: it has its own field and is always visible. */
  val count: Int
    get() = listOf(payerId != null, categoryKey != null, onlyMine, period != Period.Always).count { it }

  fun matches(expense: ExpenseRow, today: LocalDate = LocalDate.now()): Boolean =
    (text.isBlank() ||
      expense.description.contains(text.trim(), ignoreCase = true) ||
      expense.category?.label?.contains(text.trim(), ignoreCase = true) == true) &&
      (payerId == null || expense.payers.any { it.userId == payerId }) &&
      (categoryKey == null || expense.category?.key == categoryKey) &&
      (!onlyMine || expense.involvesMe) &&
      period.contains(expense.date.day(), today)
}

/** [color] is the place in the chart's colours, or null for the grey everything else shares. */
data class Slice(val key: String?, val label: String, val amountMinor: Long, val fraction: Float, val color: Int? = null)

data class Insights(
  val totalMinor: Long,
  val myShareMinor: Long,
  val myPaidMinor: Long,
  val byCategory: List<Slice>,
  val byPerson: List<Slice>,
  /** Oldest first, with the empty months in between. */
  val byMonth: List<Pair<YearMonth, Long>>,
)

object Ledgers {
  /** More slices than this stop being readable, so the rest share one. */
  const val CHART_COLORS = 5

  /** What the ring draws: the coloured categories in colour order, then one slice for the rest. */
  fun ring(slices: List<Slice>): List<Slice> {
    val (named, rest) = slices.partition { it.color != null }
    val other = rest.sumOf { it.amountMinor }
    return named.sortedBy { it.color } + if (other > 0) listOf(Slice(null, "Other", other, rest.sumOf { it.fraction.toDouble() }.toFloat())) else emptyList()
  }

  fun insights(ledger: Ledger, viewerId: String, names: Map<String, String>, today: LocalDate, period: Period = Period.Always): Insights {
    val expenses = ledger.expenses.filter { period.contains(it.date.day(), today) }
    // Ranked over the whole history, so a category keeps its colour whichever period is picked.
    val coloured =
      ledger.expenses
        .filter { it.category != null }
        .groupBy { it.category?.key }
        .mapValues { (_, rows) -> rows.sumOf { it.groupAmountMinor } }
        .entries
        .sortedByDescending { it.value }
        .take(CHART_COLORS)
        .map { it.key }
    val total = expenses.sumOf { it.groupAmountMinor }
    fun slice(key: String?, label: String, amount: Long) =
      Slice(key, label, amount, if (total == 0L) 0f else (amount.toDouble() / total).toFloat())

    val months = ledger.expenses.groupBy { YearMonth.from(it.date.day()) }.mapValues { (_, rows) -> rows.sumOf { it.groupAmountMinor } }
    val current = YearMonth.from(today)
    val last = maxOf(months.keys.maxOrNull() ?: current, current)
    return Insights(
      totalMinor = total,
      myShareMinor = expenses.sumOf { row -> row.splits.filter { it.userId == viewerId }.sumOf { it.amountMinor } },
      myPaidMinor = expenses.sumOf { row -> row.payers.filter { it.userId == viewerId }.sumOf { it.amountMinor } },
      byCategory =
        expenses
          .groupBy { it.category?.key }
          .map { (key, rows) -> slice(key, rows.first().category?.label ?: "Uncategorised", rows.sumOf { it.groupAmountMinor }).copy(color = coloured.indexOf(key).takeIf { key != null && it >= 0 }) }
          .sortedByDescending { it.amountMinor },
      byPerson =
        expenses
          .flatMap { it.splits }
          .groupBy { it.userId }
          .map { (id, shares) -> slice(id, names[id] ?: "Former member", shares.sumOf { it.amountMinor }) }
          .sortedByDescending { it.amountMinor },
      byMonth = (5L downTo 0L).map { last.minusMonths(it) }.map { it to (months[it] ?: 0L) },
    )
  }

  /** A spreadsheet of the group: a row per expense or payment, a column per person's net change. */
  fun csv(ledger: Ledger, currency: String, people: Map<String, String>): String {
    val involved =
      (ledger.expenses.flatMap { row -> row.payers.map { it.userId } + row.splits.map { it.userId } } +
          ledger.settlements.flatMap { listOf(it.fromUserId, it.toUserId) } +
          people.keys)
        .distinct()
    val header = listOf("Date", "Description", "Category", "Amount", "Currency", "Total ($currency)") + involved.map { people[it] ?: "Former member" }
    val exponent = currencyOf(currency).exponent
    fun number(minor: Long, digits: Int = exponent) = java.math.BigDecimal.valueOf(minor, digits).toPlainString()

    val expenses = ledger.expenses.map { row ->
      val paid = row.payers.groupBy { it.userId }.mapValues { (_, all) -> all.sumOf { it.amountMinor } }
      val owed = row.splits.groupBy { it.userId }.mapValues { (_, all) -> all.sumOf { it.amountMinor } }
      row.date to
        (listOf(
          row.date.day().toString(),
          row.description,
          row.category?.label.orEmpty(),
          number(row.amountMinor, currencyOf(row.currency).exponent),
          row.currency,
          number(row.groupAmountMinor),
        ) + involved.map { number((paid[it] ?: 0) - (owed[it] ?: 0)) })
    }
    val payments = ledger.settlements.map { row ->
      row.date to
        (listOf(
          row.date.day().toString(),
          "${row.fromName} paid ${row.toName}",
          "Payment",
          number(row.amountMinor, currencyOf(row.currency).exponent),
          row.currency,
          number(row.groupAmountMinor),
        ) +
          involved.map {
            number(if (it == row.fromUserId) row.groupAmountMinor else if (it == row.toUserId) -row.groupAmountMinor else 0)
          })
    }
    val rows = (expenses + payments).sortedByDescending { it.first }.map { it.second }
    // The mark at the front makes Excel read the file as UTF-8.
    return "\uFEFF" + (listOf(header) + rows).joinToString("\r\n") { row -> row.joinToString(",", transform = ::cell) } + "\r\n"
  }

  /** Quoted, and with anything a spreadsheet would run as a formula made plain text. */
  private fun cell(value: String): String {
    val risky = value.firstOrNull()?.let { it in "=+-@\t\r" } == true && value.toBigDecimalOrNull() == null
    val safe = if (risky) "'$value" else value
    return if (safe.any { it in ",\"\r\n" }) "\"" + safe.replace("\"", "\"\"") + "\"" else safe
  }
}
