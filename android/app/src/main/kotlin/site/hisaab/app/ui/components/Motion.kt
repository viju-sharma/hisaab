package site.hisaab.app.ui.components

import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LifecycleResumeEffect

/**
 * True when the phone is set to remove animations. Timed animations already finish at once then;
 * this is for the ones that never finish (drifting light, pulsing placeholders) and for delays.
 */
@Composable
fun reducedMotion(): Boolean {
  val resolver = LocalContext.current.contentResolver
  fun read() = Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
  var reduced by remember { mutableStateOf(read()) }
  // The setting can change while the app is in the background.
  LifecycleResumeEffect(resolver) {
    reduced = read()
    onPauseOrDispose {}
  }
  return reduced
}
