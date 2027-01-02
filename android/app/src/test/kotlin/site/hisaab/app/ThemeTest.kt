package site.hisaab.app

import androidx.compose.ui.unit.sp
import org.junit.Assert.assertEquals
import org.junit.Test
import site.hisaab.app.ui.theme.HisaabTypography
import site.hisaab.app.ui.theme.Tone
import site.hisaab.app.ui.theme.Type
import site.hisaab.app.ui.theme.glowFor
import site.hisaab.app.ui.theme.toneOf

class ThemeTest {
  @Test
  fun `every Material text slot is one of the four sizes`() {
    val t = HisaabTypography
    val slots =
      listOf(
        t.displayLarge, t.displayMedium, t.displaySmall,
        t.headlineLarge, t.headlineMedium, t.headlineSmall,
        t.titleLarge, t.titleMedium, t.titleSmall,
        t.bodyLarge, t.bodyMedium, t.bodySmall,
        t.labelLarge, t.labelMedium, t.labelSmall,
      )
    assertEquals(15, slots.size)
    assertEquals(setOf(40.sp, 20.sp, 14.sp, 12.sp), slots.mapTo(HashSet()) { it.fontSize })
    assertEquals(setOf(40.sp to 48.sp, 20.sp to 32.sp, 14.sp to 24.sp, 12.sp to 16.sp), slots.mapTo(HashSet()) { it.fontSize to it.lineHeight })
  }

  @Test
  fun `the named styles are the same four`() {
    val named = listOf(Type.display, Type.title, Type.body, Type.bodyStrong, Type.caption, Type.captionStrong, Type.eyebrow)
    assertEquals(setOf(40.sp, 20.sp, 14.sp, 12.sp), named.mapTo(HashSet()) { it.fontSize })
  }

  @Test
  fun `a balance leans one of three ways`() {
    assertEquals(Tone.Owed, toneOf(1))
    assertEquals(Tone.Owe, toneOf(-1))
    assertEquals(Tone.Settled, toneOf(0))
  }

  @Test
  fun `the glow is stronger in the dark, and grey when settled`() {
    assertEquals(0.30f, glowFor(Tone.Owed, dark = false).strength)
    assertEquals(0.62f, glowFor(Tone.Owed, dark = true).strength)
    val settled = glowFor(Tone.Settled, dark = true)
    assertEquals(settled.a, settled.b)
  }
}
