package site.hisaab.app.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Constraints
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import site.hisaab.app.core.splitForRoll
import site.hisaab.app.ui.theme.Settle

/**
 * An amount whose digits roll to their value when it first appears and whenever it changes. The
 * sign, commas and point stand still. For the headline figure of a screen, not for every row.
 *
 * A screen reader is given the plain amount once. An amount too wide for its space is drawn smaller
 * rather than cut off: a balance with its end missing is worse than a small one.
 */
@Composable
fun RollingMoney(text: String, style: TextStyle, modifier: Modifier = Modifier, color: Color = Color.Unspecified) {
  val cells = remember(text) { splitForRoll(text) }
  val still = reducedMotion()
  Row(
    modifier
      .clearAndSetSemantics { contentDescription = text }
      .layout { measurable, constraints ->
        val placeable = measurable.measure(Constraints())
        val fit = if (constraints.hasBoundedWidth && placeable.width > 0) min(1f, constraints.maxWidth / placeable.width.toFloat()) else 1f
        layout((placeable.width * fit).roundToInt(), (placeable.height * fit).roundToInt()) {
          placeable.placeWithLayer(0, 0) {
            scaleX = fit
            scaleY = fit
            transformOrigin = TransformOrigin(0f, 0f)
          }
        }
      }
  ) {
    var order = 0
    cells.forEach { cell ->
      // Named from the right: see splitForRoll.
      key(cell.key) {
        if (cell.digit == null) Text(cell.char.toString(), style = style, color = color, maxLines = 1, softWrap = false)
        else Digit(cell.digit, order++, style, color, still)
      }
    }
  }
}

@Composable
private fun Digit(digit: Int, order: Int, style: TextStyle, color: Color, still: Boolean) {
  // Starts at nought and rolls up, each column a moment after the one before it.
  var shown by remember { mutableIntStateOf(if (still) digit else 0) }
  LaunchedEffect(digit, still) {
    if (shown != digit) {
      if (!still) delay(order * 40L)
      shown = digit
    }
  }
  AnimatedContent(
    shown,
    Modifier.clipToBounds(),
    transitionSpec = {
      val up = targetState > initialState
      (slideInVertically(tween(700, easing = Settle)) { if (up) it else -it } togetherWith slideOutVertically(tween(700, easing = Settle)) { if (up) -it else it })
        .using(SizeTransform(clip = true))
    },
    label = "digit",
  ) { value ->
    Text(value.toString(), style = style, color = color, maxLines = 1, softWrap = false)
  }
}
