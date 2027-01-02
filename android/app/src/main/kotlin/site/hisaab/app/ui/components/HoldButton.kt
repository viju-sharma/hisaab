package site.hisaab.app.ui.components

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import site.hisaab.app.core.holdFires
import site.hisaab.app.core.holdProgress
import site.hisaab.app.ui.LocalUi
import site.hisaab.app.ui.theme.Type
import site.hisaab.app.ui.theme.hisaab

/**
 * For things that cannot be taken back: press and hold while the button fills from the left, and
 * it happens when it is full. Letting go early, sliding off, or the app going to the background
 * cancels and empties it.
 *
 * Holding is not possible for everyone. A screen reader's activate, or Enter or Space on a
 * keyboard, is an ordinary press instead: it asks in a plain dialog when [confirmTitle] is given,
 * and acts at once when the button already sits inside the dialog that asks.
 *
 * [canStart] is asked as the finger lands, so a form can say what is missing straight away rather
 * than after the hold.
 */
@Composable
fun HoldButton(
  text: String,
  onConfirm: () -> Unit,
  modifier: Modifier = Modifier,
  danger: Boolean = false,
  enabled: Boolean = true,
  busy: Boolean = false,
  sweep: Color = if (danger) MaterialTheme.colorScheme.error else MaterialTheme.hisaab.textDim,
  confirmTitle: String? = null,
  confirmBody: String = "",
  confirmLabel: String = "Confirm",
  canStart: () -> Boolean = { true },
) {
  val ui = LocalUi.current
  val colors = MaterialTheme.hisaab
  val live = enabled && !busy
  val confirm by rememberUpdatedState(onConfirm)
  val may by rememberUpdatedState(canStart)
  var pressing by remember { mutableStateOf(false) }
  var asking by remember { mutableStateOf(false) }
  val filled = remember { mutableFloatStateOf(0f) }

  LaunchedEffect(pressing) {
    if (!pressing) {
      animate(filled.floatValue, 0f, animationSpec = tween(200)) { value, _ -> filled.floatValue = value }
      return@LaunchedEffect
    }
    // The frame clock, not an animation: turning animations off must not make this instant.
    val started = withFrameMillis { it }
    while (true) {
      val now = withFrameMillis { it }
      filled.floatValue = holdProgress(started, now)
      if (holdFires(started, now)) {
        ui.tick()
        confirm()
        pressing = false
        break
      }
    }
  }
  LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) { pressing = false }
  LaunchedEffect(live) { if (!live) pressing = false }

  fun press() {
    if (!live || !may()) return
    if (confirmTitle != null) asking = true else confirm()
  }

  Box(
    modifier
      .heightIn(min = 48.dp)
      .graphicsLayer {
        val scale = if (pressing) 0.98f else 1f
        scaleX = scale
        scaleY = scale
      }
      .clip(CircleShape)
      .background(if (enabled) colors.text else colors.text.copy(alpha = 0.38f))
      .drawBehind { if (filled.floatValue > 0f) drawRect(sweep, size = Size(size.width * filled.floatValue, size.height)) }
      .semantics(mergeDescendants = true) {
        role = Role.Button
        if (!live) disabled()
        onClick {
          press()
          true
        }
      }
      .focusable(live)
      .onKeyEvent {
        if (it.type == KeyEventType.KeyUp && (it.key == Key.Enter || it.key == Key.NumPadEnter || it.key == Key.Spacebar)) {
          press()
          true
        } else false
      }
      .pointerInput(live) {
        if (!live) return@pointerInput
        awaitEachGesture {
          awaitFirstDown()
          if (!may()) {
            waitForUpOrCancellation()
            return@awaitEachGesture
          }
          pressing = true
          ui.pressFeel()
          // Null when the finger slides off or the touch is taken away: either way, not a hold.
          waitForUpOrCancellation()
          if (pressing) {
            pressing = false
            ui.rejectFeel()
          }
        }
      }
      .padding(horizontal = 24.dp),
    contentAlignment = Alignment.Center,
  ) {
    if (busy) {
      CircularProgressIndicator(Modifier.size(24.dp).semantics { contentDescription = "Working" }, color = colors.page, strokeWidth = 2.dp)
    } else {
      Text(text, style = Type.bodyStrong, color = colors.page, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
  }

  if (asking && confirmTitle != null) {
    Confirm(confirmTitle, confirmBody, confirmLabel, onConfirm = { confirm() }, onDismiss = { asking = false }, danger = danger)
  }
}
