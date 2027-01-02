package site.hisaab.app.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import kotlinx.coroutines.flow.collectLatest

private const val MAX_TILT = 14f

/**
 * Cards in a sideways row lean with the speed of the flick, up to 14 degrees, and settle flat when
 * it stops. Nothing moves when animations are turned off.
 */
@Composable
fun Modifier.velocityTilt(state: LazyListState): Modifier {
  if (reducedMotion()) return this
  val tilt = remember { Animatable(0f) }
  val density = LocalDensity.current.density
  LaunchedEffect(state, density) {
    snapshotFlow { state.isScrollInProgress }.collectLatest { moving ->
      if (!moving) {
        tilt.animateTo(0f, spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessLow))
        return@collectLatest
      }
      var last = state.travelled()
      var lastAt = withFrameNanos { it }
      var speed = 0f
      while (true) {
        val now = withFrameNanos { it }
        val at = state.travelled()
        val elapsed = ((now - lastAt) / 1_000_000f).coerceAtLeast(1f)
        // dp per millisecond, smoothed so one odd frame does not make the cards twitch.
        speed = speed * 0.6f + ((at - last) / density / elapsed) * 0.4f
        last = at
        lastAt = now
        tilt.snapTo((speed * 9f).coerceIn(-MAX_TILT, MAX_TILT))
      }
    }
  }
  // Read in the draw phase only.
  return graphicsLayer { rotationY = tilt.value }
}

/** How far the row has been scrolled, near enough: its cards are all one width. */
private fun LazyListState.travelled(): Float {
  val first = layoutInfo.visibleItemsInfo.firstOrNull() ?: return 0f
  return firstVisibleItemIndex.toFloat() * (first.size + layoutInfo.mainAxisItemSpacing) + firstVisibleItemScrollOffset
}
