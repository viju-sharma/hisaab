package site.hisaab.app

import org.junit.Assert.assertEquals
import org.junit.Test
import site.hisaab.app.core.splitForRoll

class RollTest {
  @Test
  fun `digits roll and everything else stands still`() {
    val cells = splitForRoll("₹9,300.00")
    assertEquals(listOf(null, 9, null, 3, 0, 0, null, 0, 0), cells.map { it.digit })
    assertEquals("₹9,300.00", cells.joinToString("") { it.char.toString() })
  }

  @Test
  fun `columns are named from the right, so a shorter amount keeps its paise`() {
    val long = splitForRoll("₹9,300.00")
    val short = splitForRoll("₹0.00")
    assertEquals(long.takeLast(3).map { it.key }, short.takeLast(3).map { it.key })
  }

  @Test
  fun `no column is named twice, and none is left over when the amount shrinks`() {
    val long = splitForRoll("₹9,300.00").map { it.key }
    val short = splitForRoll("₹0.00").map { it.key }
    assertEquals(long.size, long.toSet().size)
    assertEquals(short.size, short.toSet().size)
    assertEquals(5, short.size)
  }

  @Test
  fun `text with no digits is left alone`() {
    assertEquals(listOf(null, null), splitForRoll("--").map { it.digit })
    assertEquals(emptyList<Any>(), splitForRoll(""))
  }
}
