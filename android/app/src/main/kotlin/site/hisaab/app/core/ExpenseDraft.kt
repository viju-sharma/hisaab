package site.hisaab.app.core

import java.time.LocalDate
import kotlinx.serialization.Serializable
import site.hisaab.app.data.ExpenseDetail
import site.hisaab.app.data.ExpenseInput
import site.hisaab.app.data.PayerInput

enum class SplitMode(val label: String) {
  Equal("Equally"),
  Exact("Amounts"),
  Percent("Percent"),
  Shares("Shares"),
}

/**
 * The expense form exactly as typed. Kept as text so nothing is lost or reformatted while someone
 * is typing, and serializable so it survives the app being closed behind a phone call.
 */
@Serializable
data class ExpenseDraft(
  /** Fixed when the form opens, so sending twice can never add two expenses. */
  val id: String,
  val description: String = "",
  val notes: String = "",
  val categoryId: String? = null,
  val currency: String,
  val amount: String = "",
  val rate: String = "",
  val day: String,
  val payers: Set<String>,
  val paid: Map<String, String> = emptyMap(),
  val mode: SplitMode = SplitMode.Equal,
  val included: Set<String>,
  val exact: Map<String, String> = emptyMap(),
  val percent: Map<String, String> = emptyMap(),
  val shares: Map<String, Int> = emptyMap(),
) {
  val total: Long
    get() = Money.parse(amount, currency) ?: 0

  /** The first thing wrong, in the order it appears on screen, or null when it can be saved. */
  fun problem(groupCurrency: String): String? {
    if (total <= 0) return "Enter an amount greater than zero."
    if (total > MAX_AMOUNT_MINOR) return "That amount is too large."
    if (description.isBlank()) return "What was it for?"
    if (currency != groupCurrency && rateValue() == null) return "Enter the exchange rate."
    if (payers.isEmpty()) return "Say who paid."
    if (payers.size > 1) {
      val gap = total - payerInputs().sumOf { it.amountMinor }
      if (gap > 0) return "${Money.format(gap, currency)} of what was paid is missing."
      if (gap < 0) return "What was paid is ${Money.format(-gap, currency)} over the total."
    }
    return try {
      preview()
      null
    } catch (error: SplitException) {
      error.message
    }
  }

  fun preview(): Map<String, Long> = Splitter.compute(total, split(), currency)

  fun payerInputs(): List<PayerInput> =
    if (payers.size == 1) listOf(PayerInput(payers.single(), total))
    else payers.map { PayerInput(it, Money.parse(paid[it].orEmpty(), currency) ?: 0) }.filter { it.amountMinor > 0 }

  fun split(): SplitInput {
    val people = included.sorted()
    return when (mode) {
      SplitMode.Equal -> SplitInput.Equal(people)
      SplitMode.Exact ->
        SplitInput.Exact(people.map { SplitInput.Amount(it, Money.parse(exact[it].orEmpty(), currency) ?: 0) }.filter { it.amountMinor > 0 })
      SplitMode.Percent ->
        // Hundredths of a percent are read the way hundredths of a rupee are.
        SplitInput.Percent(people.map { SplitInput.Share(it, (Money.parse(percent[it].orEmpty(), "INR") ?: 0).coerceAtMost(10_000).toInt()) }.filter { it.percentBp > 0 })
      SplitMode.Shares -> SplitInput.Shares(people.map { SplitInput.Weight(it, shares[it] ?: 1) }.filter { it.weight > 0 })
    }
  }

  fun rateValue(): Double? = rate.toDoubleOrNull()?.takeIf { it > 0 && it < 1_000_000 }

  fun toInput(groupId: String, groupCurrency: String, editing: ExpenseDetail?) =
    ExpenseInput(
      id = if (editing == null) id else null,
      groupId = groupId,
      description = description.trim(),
      notes = notes.trim(),
      categoryId = categoryId,
      currency = currency,
      amountMinor = total,
      exchangeRate = if (currency == groupCurrency) 1.0 else rateValue() ?: 1.0,
      date = day,
      payers = payerInputs(),
      split = split(),
      expectedUpdatedAt = editing?.updatedAt,
    )

  companion object {
    fun new(viewerId: String, members: List<String>, currency: String, today: LocalDate) =
      ExpenseDraft(
        id = Ids.new(),
        currency = currency,
        day = today.toString(),
        payers = setOf(viewerId),
        included = members.toSet(),
      )

    fun of(detail: ExpenseDetail): ExpenseDraft {
      val shares = detail.splits
      return ExpenseDraft(
        id = detail.id,
        description = detail.description,
        notes = detail.notes.orEmpty(),
        categoryId = detail.category?.id,
        currency = detail.currency,
        amount = Money.toInput(detail.amountMinor, detail.currency),
        rate = if (detail.currency == detail.group.currency) "" else Money.rate(detail.exchangeRate),
        day = detail.date.day().toString(),
        payers = detail.payers.mapTo(LinkedHashSet()) { it.userId },
        paid = detail.payers.associate { it.userId to Money.toInput(it.amountMinor, detail.currency) },
        mode =
          when (detail.splitMethod) {
            "EQUAL" -> SplitMode.Equal
            "PERCENT" -> SplitMode.Percent
            "SHARES" -> SplitMode.Shares
            // Itemised splits are edited as the amounts they came to.
            else -> SplitMode.Exact
          },
        included = shares.mapTo(LinkedHashSet()) { it.userId },
        exact = shares.associate { it.userId to Money.toInput(it.amountMinor, detail.currency) },
        percent = shares.filter { it.percentBp != null }.associate { it.userId to Money.toInput(it.percentBp!!.toLong(), "INR") },
        shares = shares.filter { it.weight != null }.associate { it.userId to it.weight!! },
      )
    }
  }
}
