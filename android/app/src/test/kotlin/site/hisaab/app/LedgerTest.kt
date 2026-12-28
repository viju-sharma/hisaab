package site.hisaab.app

import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import site.hisaab.app.core.ExpenseDraft
import site.hisaab.app.core.LedgerFilter
import site.hisaab.app.core.Ledgers
import site.hisaab.app.core.Period
import site.hisaab.app.core.SplitMode
import site.hisaab.app.data.Author
import site.hisaab.app.data.Category
import site.hisaab.app.data.ExpenseInput
import site.hisaab.app.data.ExpenseRow
import site.hisaab.app.data.HisaabJson
import site.hisaab.app.data.Ledger
import site.hisaab.app.data.Payment

class LedgerTest {
  private fun row(id: String, what: String, amount: Long, day: String, category: Category? = null, payer: String = "a") =
    ExpenseRow(
      id, what, "INR", amount, amount, Instant.parse("${day}T00:00:00Z"), category, Author(payer),
      payers = listOf(ExpenseRow.Payer(payer, amountMinor = amount)),
      splits = listOf(ExpenseRow.Share("a", amount / 2), ExpenseRow.Share("b", amount - amount / 2)),
      involvesMe = true,
    )

  private val food = Category("1", "food", "Food")
  private val ledger =
    Ledger(
      listOf(row("1", "Dinner", 10000, "2026-12-02", food), row("2", "=HYPERLINK(\"x\")", 5001, "2026-10-31", payer = "b")),
      listOf(Payment("p", "b", "a", "INR", 2000, date = Instant.parse("2026-12-05T00:00:00Z"), fromName = "Bina", toName = "Asha")),
    )
  private val names = mapOf("a" to "Asha", "b" to "Bina, Jr")

  @Test
  fun `insights add up and keep empty months`() {
    val result = Ledgers.insights(ledger, "a", names, LocalDate.parse("2026-12-28"))
    assertEquals(15001, result.totalMinor)
    assertEquals(10000, result.myPaidMinor)
    assertEquals(7500, result.myShareMinor)
    assertEquals(result.totalMinor, result.byCategory.sumOf { it.amountMinor })
    assertEquals(result.totalMinor, result.byPerson.sumOf { it.amountMinor })
    assertEquals(6, result.byMonth.size)
    assertEquals(YearMonth.of(2026, 11) to 0L, result.byMonth[4])
  }

  @Test
  fun `the spreadsheet quotes names, blocks formulas and balances to zero`() {
    val lines = Ledgers.csv(ledger, "INR", names).trim('\uFEFF').trim().split("\r\n")
    assertEquals(4, lines.size)
    assertTrue(lines[0].endsWith("Asha,\"Bina, Jr\""))
    assertEquals("2026-12-05,Bina paid Asha,Payment,20.00,INR,20.00,-20.00,20.00", lines[1])
    assertTrue(lines[3], lines[3].contains("\"'=HYPERLINK(\"\"x\"\")\""))
    for (line in lines.drop(1)) assertEquals(0.0, line.split(",").takeLast(2).sumOf { it.toDouble() }, 0.0)
  }

  @Test
  fun `periods are whole months and colours do not move between them`() {
    val today = LocalDate.parse("2027-01-31")
    fun days(period: Period) = listOf("2026-10-31", "2026-11-01", "2026-12-31", "2027-01-01").filter { period.contains(LocalDate.parse(it), today) }
    assertEquals(listOf("2027-01-01"), days(Period.ThisMonth))
    assertEquals(listOf("2026-12-31"), days(Period.LastMonth))
    assertEquals(listOf("2026-11-01", "2026-12-31", "2027-01-01"), days(Period.ThreeMonths))
    assertEquals(listOf("2027-01-01"), days(Period.ThisYear))

    val now = LocalDate.parse("2026-12-28")
    val all = Ledgers.insights(ledger, "a", names, now)
    val month = Ledgers.insights(ledger, "a", names, now, Period.ThisMonth)
    assertEquals(10000, month.totalMinor)
    assertEquals(all.byMonth, month.byMonth)
    assertEquals(0, month.byCategory.single().color)
    assertEquals(listOf("Food" to 10000L, "Other" to 5001L), Ledgers.ring(all.byCategory).map { it.label to it.amountMinor })
  }

  @Test
  fun `filters combine`() {
    fun found(filter: LedgerFilter) = ledger.expenses.filter(filter::matches).map { it.id }
    assertEquals(listOf("1"), found(LedgerFilter(text = " dinn")))
    assertEquals(listOf("1"), found(LedgerFilter(text = "FOOD")))
    assertEquals(listOf("2"), found(LedgerFilter(payerId = "b")))
    assertEquals(emptyList<String>(), found(LedgerFilter(payerId = "b", categoryKey = "food")))
  }

  private val draft = ExpenseDraft.new("a", listOf("a", "b", "c"), "INR", LocalDate.parse("2026-12-28"))

  @Test
  fun `a draft says what is missing, then saves`() {
    assertEquals("Enter an amount greater than zero.", draft.problem("INR"))
    assertEquals("What was it for?", draft.copy(amount = "100").problem("INR"))
    val ready = draft.copy(amount = "100", description = "Tea")
    assertNull(ready.problem("INR"))
    assertEquals(mapOf("a" to 3334L, "b" to 3333L, "c" to 3333L), ready.preview())
    assertEquals("Enter the exchange rate.", ready.copy(currency = "USD").problem("INR"))
    assertEquals("Pick at least one person.", ready.copy(included = emptySet()).problem("INR"))
    assertEquals("₹40 of what was paid is missing.", ready.copy(payers = setOf("a", "b"), paid = mapOf("a" to "60")).problem("INR"))
    assertEquals("Percentages add up to 90.00%, not 100%.", ready.copy(mode = SplitMode.Percent, percent = mapOf("a" to "50", "b" to "40")).problem("INR"))
    assertEquals("₹0.50 still unassigned.", ready.copy(mode = SplitMode.Exact, exact = mapOf("a" to "50", "b" to "49.5")).problem("INR"))
  }

  @Test
  fun `what is sent has the shape the server reads`() {
    val input = draft.copy(amount = "100", description = " Tea ", mode = SplitMode.Shares, shares = mapOf("a" to 2, "c" to 0)).toInput("g", "INR", null)
    val json = HisaabJson.encodeToString(ExpenseInput.serializer(), input)
    assertTrue(json, json.contains("\"split\":{\"method\":\"SHARES\",\"shares\":[{\"userId\":\"a\",\"weight\":2},{\"userId\":\"b\",\"weight\":1}]}"))
    assertTrue(json, json.contains("\"description\":\"Tea\"") && json.contains("\"date\":\"2026-12-28\"") && !json.contains("expectedUpdatedAt"))
  }

  @Test
  fun `a draft survives being put away and brought back`() {
    val typed = draft.copy(amount = "12.", mode = SplitMode.Exact, exact = mapOf("a" to "1"))
    assertEquals(typed, HisaabJson.decodeFromString(ExpenseDraft.serializer(), HisaabJson.encodeToString(ExpenseDraft.serializer(), typed)))
  }
}
