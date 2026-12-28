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

data class LedgerFilter(
  val text: String = "",
  val payerId: String? = null,
  val categoryKey: String? = null,
  val onlyMine: Boolean = false,
) {
  /** Text is excluded: it has its own field and is always visible. */
  val count: Int
    get() = listOf(payerId != null, categoryKey != null, onlyMine).count { it }

  fun matches(expense: ExpenseRow): Boolean =
    (text.isBlank() ||
      expense.description.contains(text.trim(), ignoreCase = true) ||
      expense.category?.label?.contains(text.trim(), ignoreCase = true) == true) &&
      (payerId == null || expense.payers.any { it.userId == payerId }) &&
      (categoryKey == null || expense.category?.key == categoryKey) &&
      (!onlyMine || expense.involvesMe)
}

data class Slice(val key: String?, val label: String, val amountMinor: Long, val fraction: Float)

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
  fun insights(ledger: Ledger, viewerId: String, names: Map<String, String>, today: LocalDate): Insights {
    val expenses = ledger.expenses
    val total = expenses.sumOf { it.groupAmountMinor }
    fun slice(key: String?, label: String, amount: Long) =
      Slice(key, label, amount, if (total == 0L) 0f else (amount.toDouble() / total).toFloat())

    val months = expenses.groupBy { YearMonth.from(it.date.day()) }.mapValues { (_, rows) -> rows.sumOf { it.groupAmountMinor } }
    val current = YearMonth.from(today)
    val last = maxOf(months.keys.maxOrNull() ?: current, current)
    return Insights(
      totalMinor = total,
      myShareMinor = expenses.sumOf { row -> row.splits.filter { it.userId == viewerId }.sumOf { it.amountMinor } },
      myPaidMinor = expenses.sumOf { row -> row.payers.filter { it.userId == viewerId }.sumOf { it.amountMinor } },
      byCategory =
        expenses
          .groupBy { it.category?.key }
          .map { (key, rows) -> slice(key, rows.first().category?.label ?: "Uncategorised", rows.sumOf { it.groupAmountMinor }) }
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
