package site.hisaab.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.EaseInOut
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import site.hisaab.app.ui.theme.Tone
import site.hisaab.app.ui.theme.Type
import site.hisaab.app.ui.theme.glowFor
import site.hisaab.app.ui.theme.hisaab
import site.hisaab.app.ui.theme.isDark
import site.hisaab.app.ui.theme.money

@Composable
fun toneColor(tone: Tone): Color =
  when (tone) {
    Tone.Owed -> MaterialTheme.money.positive
    Tone.Owe -> MaterialTheme.money.negative
    Tone.Settled -> MaterialTheme.money.settled
  }

/**
 * The only place in the app with coloured light: two soft patches inside the card, cut off by its
 * corners and drifting slowly. Used for exactly three things: the overall balance on Home, the
 * balance at the top of a group, and the amount when settling up. Never for lists, forms, the bar
 * or the page.
 */
@Composable
fun LitCard(tone: Tone, modifier: Modifier = Modifier, lit: Boolean = true, content: @Composable ColumnScope.() -> Unit) {
  val colors = MaterialTheme.hisaab
  val dark = MaterialTheme.isDark
  val glow = glowFor(tone, dark)
  val main by animateColorAsState(glow.a, tween(600), label = "glow")
  val second by animateColorAsState(glow.b, tween(600), label = "glow2")
  val strength by animateFloatAsState(if (lit) glow.strength else 0f, tween(600), label = "strength")
  val drift: State<Float> =
    if (reducedMotion()) remember { mutableFloatStateOf(0.5f) }
    else rememberInfiniteTransition(label = "drift").animateFloat(0f, 1f, infiniteRepeatable(tween(10_000, easing = EaseInOut), RepeatMode.Reverse), label = "drift")
  val shape = MaterialTheme.shapes.extraLarge
  val outline = if (dark) Brush.verticalGradient(0f to colors.shine, 1f to Color(0x1FFFFFFF), endY = 96f) else edge()

  Column(
    modifier
      .fillMaxWidth()
      .shadow(if (dark) 0.dp else 24.dp, shape, clip = false, ambientColor = colors.shadow, spotColor = colors.shadow)
      .clip(shape)
      .background(Brush.verticalGradient(listOf(colors.layerTop, colors.layerBottom)))
      .drawBehind {
        if (strength <= 0f) return@drawBehind
        // Only the draw phase reads the drift, so the card is not recomposed sixty times a second.
        val t = drift.value
        rotate(8f * t) {
          translate((-0.03f + 0.07f * t) * size.width, (0.02f - 0.05f * t) * size.height) {
            patch(main, strength, Offset(1.012f * size.width, -0.076f * size.height), 0.736f * size.width, 0.8f * size.height)
            patch(second, strength * 0.55f, Offset(-0.14f * size.width, 1.236f * size.height), 0.704f * size.width, 0.736f * size.height)
          }
        }
      }
      .border(1.dp, outline, shape)
      .padding(24.dp),
  ) {
    CompositionLocalProvider(LocalContentColor provides colors.text) { content() }
  }
}

/** A soft oval of light, gone by 72% of the way out. */
private fun DrawScope.patch(color: Color, alpha: Float, center: Offset, radiusX: Float, radiusY: Float) {
  if (radiusX <= 0f || radiusY <= 0f) return
  val brush = Brush.radialGradient(0f to color.copy(alpha = alpha), 0.72f to Color.Transparent, center = center, radius = radiusX)
  scale(1f, radiusY / radiusX, pivot = center) { drawCircle(brush, radiusX, center) }
}

/** The line above the figure in a lit card: a dot in the balance's colour and what it means. */
@Composable
fun Eyebrow(text: String, tone: Tone, modifier: Modifier = Modifier) {
  val color = toneColor(tone)
  val ring = glowFor(tone, MaterialTheme.isDark).a.copy(alpha = 0.18f)
  Row(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
    Box(Modifier.size(16.dp).clip(CircleShape).background(ring), contentAlignment = Alignment.Center) { Box(Modifier.size(8.dp).clip(CircleShape).background(color)) }
    Text(
      text.uppercase(),
      // Read as the sentence it is, not as capitals.
      Modifier.semantics { contentDescription = text }.skeleton(),
      style = Type.eyebrow,
      color = color,
      maxLines = 2,
      overflow = TextOverflow.Ellipsis,
    )
  }
}
