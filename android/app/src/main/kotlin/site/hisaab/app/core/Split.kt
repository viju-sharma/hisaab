package site.hisaab.app.core

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** How a total is divided. The shape is the API's own, so it is sent as it is. */
@Serializable
sealed interface SplitInput {
  @Serializable @SerialName("EQUAL") data class Equal(val participants: List<String>) : SplitInput

  @Serializable @SerialName("SHARES") data class Shares(val shares: List<Weight>) : SplitInput

  @Serializable @SerialName("PERCENT") data class Percent(val percents: List<Share>) : SplitInput

  @Serializable @SerialName("EXACT") data class Exact(val amounts: List<Amount>) : SplitInput

  @Serializable data class Weight(val userId: String, val weight: Int)

  @Serializable data class Share(val userId: String, val percentBp: Int)

  @Serializable data class Amount(val userId: String, val amountMinor: Long)
}

class SplitException(message: String) : Exception(message)

/**
 * A preview of what the server will store. Mirrors lib/split.ts, down to who gets the leftover
 * paisa, and is tested against answers generated from it. The server always recomputes.
 */
object Splitter {
  fun compute(total: Long, input: SplitInput, currency: String): Map<String, Long> =
    when (input) {
      is SplitInput.Equal -> allocate(total, input.participants.map { it to 1L })
      is SplitInput.Shares -> allocate(total, input.shares.map { it.userId to it.weight.toLong() })
      is SplitInput.Percent -> {
        val sum = input.percents.sumOf { it.percentBp }
        if (sum != 10_000) {
          throw SplitException("Percentages add up to ${"%.2f".format(sum / 100.0)}%, not 100%.")
        }
        allocate(total, input.percents.map { it.userId to it.percentBp.toLong() })
      }
      is SplitInput.Exact -> {
        val gap = total - input.amounts.sumOf { it.amountMinor }
        if (gap > 0) throw SplitException("${Money.format(gap, currency)} still unassigned.")
        if (gap < 0) throw SplitException("${Money.format(-gap, currency)} over the total.")
        input.amounts.associate { it.userId to it.amountMinor }
      }
    }

  /** Largest remainder first, ties by id, so the parts always add back up to the total. */
  private fun allocate(total: Long, weights: List<Pair<String, Long>>): Map<String, Long> {
    if (weights.isEmpty()) throw SplitException("Pick at least one person.")
    val sum = weights.sumOf { it.second }
    if (sum <= 0) throw SplitException("Shares must add up to more than zero.")

    val floors = weights.map { (id, weight) -> Triple(id, total * weight / sum, total * weight % sum) }
    val leftover = (total - floors.sumOf { it.second }).toInt()
    val bonus =
      floors
        .sortedWith(compareByDescending<Triple<String, Long, Long>> { it.third }.thenBy { it.first })
        .take(leftover)
        .mapTo(HashSet()) { it.first }
    return floors.associate { (id, floor, _) -> id to floor + if (id in bonus) 1 else 0 }
  }
}
