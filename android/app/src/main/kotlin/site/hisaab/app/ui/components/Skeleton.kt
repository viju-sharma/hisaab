package site.hisaab.app.ui.components

import androidx.compose.animation.core.EaseInOut
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import site.hisaab.app.ui.theme.hisaab

/**
 * Whether what is being drawn is a stand-in for data that has not arrived. [order] staggers the
 * hand-over, so the bars become text one after another rather than all at once.
 */
@Immutable data class Skeleton(val on: Boolean, val order: Int = 0)

val LocalSkeleton = compositionLocalOf { Skeleton(false) }

/**
 * Draws a screen's real layout with made-up values while [on], every piece of text covered by a
 * bar exactly where it sits. When the data arrives the same layout is kept and the bars fade into
 * the words, so nothing jumps.
 */
@Composable
fun Skeletons(on: Boolean, order: Int = 0, content: @Composable () -> Unit) {
  CompositionLocalProvider(LocalSkeleton provides Skeleton(on, order), content = content)
}

/**
 * Covers this piece of text (or, with [inset] 0, this whole tile) with a grey bar while the screen
 * is a skeleton. [inset] is how much of the height to leave clear above and below, so the bar is
 * about as tall as the letters rather than the line.
 */
@Composable
fun Modifier.skeleton(radius: Dp = 8.dp, inset: Float = 0.22f): Modifier {
  val state = LocalSkeleton.current
  val cover by animateFloatAsState(if (state.on) 1f else 0f, tween(450, delayMillis = if (state.on) 0 else state.order * 45), label = "skeleton")
  if (!state.on && cover == 0f) return this
  val color = MaterialTheme.hisaab.skeleton
  val pulse: State<Float> =
    if (reducedMotion()) remember { mutableFloatStateOf(1f) }
    else rememberInfiniteTransition(label = "skeleton").animateFloat(1f, 0.35f, infiniteRepeatable(tween(1100, easing = EaseInOut), RepeatMode.Reverse), label = "pulse")
  return then(if (state.on) Modifier.clearAndSetSemantics {} else Modifier)
    .drawWithContent {
      drawContent()
      val top = size.height * inset
      drawRoundRect(color, Offset(0f, top), Size(size.width, size.height - 2 * top), CornerRadius(radius.toPx()), alpha = (cover * pulse.value).coerceIn(0f, 1f))
    }
    .graphicsLayer { alpha = 1f - cover }
}
