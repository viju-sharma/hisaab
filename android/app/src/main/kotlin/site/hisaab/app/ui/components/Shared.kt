package site.hisaab.app.ui.components

import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.navigation3.ui.LocalNavAnimatedContentScope
import site.hisaab.app.ui.theme.Settle

/** Set by the root around the screens. Null anywhere else, where [shared] then does nothing. */
@OptIn(ExperimentalSharedTransitionApi::class)
val LocalSharedScope = compositionLocalOf<SharedTransitionScope?> { null }

/**
 * Marks something that travels between two screens: a group's mark and name from its row into the
 * group's header, an expense's name into its detail. Both ends use the same [key].
 *
 * [resize] is for text, which is a different size at each end: it is scaled along the way.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun Modifier.shared(key: String, resize: Boolean = false): Modifier {
  val scope = LocalSharedScope.current ?: return this
  val screen = LocalNavAnimatedContentScope.current
  return with(scope) {
    val state = rememberSharedContentState(key)
    if (resize) this@shared.sharedBounds(state, screen, boundsTransform = { _, _ -> tween(500, easing = Settle) })
    else this@shared.sharedElement(state, screen, boundsTransform = { _, _ -> tween(500, easing = Settle) })
  }
}
