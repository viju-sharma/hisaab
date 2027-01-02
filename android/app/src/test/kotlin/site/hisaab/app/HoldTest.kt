package site.hisaab.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import site.hisaab.app.core.HOLD_MS
import site.hisaab.app.core.holdFires
import site.hisaab.app.core.holdProgress

class HoldTest {
  @Test
  fun `letting go a moment early cancels`() {
    assertEquals(900L, HOLD_MS)
    assertFalse(holdFires(0, 899))
    assertTrue(holdFires(0, 900))
    assertTrue(holdFires(1_000, 2_500))
  }

  @Test
  fun `the fill follows the time held and stops at the ends`() {
    assertEquals(0.5f, holdProgress(0, 450))
    assertEquals(0f, holdProgress(100, 100))
    assertEquals(1f, holdProgress(0, 5_000))
    // A clock that steps backwards must not draw a negative fill.
    assertEquals(0f, holdProgress(500, 400))
    assertFalse(holdFires(500, 400))
  }
}
