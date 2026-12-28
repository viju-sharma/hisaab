package site.hisaab.app

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import site.hisaab.app.core.Ids
import site.hisaab.app.core.Money
import site.hisaab.app.core.SplitException
import site.hisaab.app.core.SplitInput
import site.hisaab.app.core.Splitter
import site.hisaab.app.core.currencyOf
import site.hisaab.app.data.HisaabJson

/** Checks the app against answers written by the server's own code. See `pnpm fixtures`. */
class MoneyTest {
  @Serializable
  private data class Fixtures(
    val exponents: Map<String, Int>,
    val splits: List<Case>,
    val format: List<Text>,
    val parse: List<Text>,
  )

  @Serializable private data class Case(val total: Long, val input: JsonObject, val result: JsonArray? = null)

  @Serializable private data class Text(val code: String, val text: String, val minor: Long? = null)

  private val fixtures =
    HisaabJson.decodeFromString<Fixtures>(
      javaClass.classLoader!!.getResource("money-fixtures.json")!!.readText()
    )

  @Test
  fun `splits exactly as the server does`() {
    assertTrue(fixtures.splits.size >= 300)
    for (case in fixtures.splits) {
      val input = HisaabJson.decodeFromJsonElement(SplitInput.serializer(), case.input)
      val expected =
        case.result?.associate { it.jsonArray[0].jsonPrimitive.content to it.jsonArray[1].jsonPrimitive.long }
      val actual =
        try {
          Splitter.compute(case.total, input, "INR")
        } catch (_: SplitException) {
          null
        }
      assertEquals("$case", expected, actual)
    }
  }

  @Test
  fun `writes and reads amounts as the server does`() {
    for ((code, exponent) in fixtures.exponents) assertEquals(exponent, currencyOf(code).exponent)
    for (case in fixtures.format) assertEquals(case.text, Money.format(case.minor!!, case.code))
    for (case in fixtures.parse) assertEquals("$case", case.minor, Money.parse(case.text, case.code))
  }

  @Test
  fun `an amount survives being put in a field and read back`() {
    for (minor in listOf(1L, 50, 1999, 100, 2_000_000_000)) for (code in listOf("INR", "JPY")) {
      assertEquals(minor, Money.parse(Money.toInput(minor, code), code))
    }
  }

  @Test
  fun `makes ids the server accepts`() {
    val ids = List(1000) { Ids.new() }
    assertTrue(ids.all { Regex("^c[a-z0-9]{24}$").matches(it) })
    assertEquals(ids.size, ids.toSet().size)
  }
}
