package site.hisaab.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import site.hisaab.app.auth.AuthState
import site.hisaab.app.data.ThemeChoice
import site.hisaab.app.ui.HisaabRoot
import site.hisaab.app.ui.theme.HisaabTheme
import site.hisaab.app.ui.theme.isDark

class MainActivity : ComponentActivity() {
  /** A link waiting to be opened. Survives being sent through sign-in first. */
  private var link by mutableStateOf<String?>(null)
  private var theme: ThemeChoice? by mutableStateOf(null)

  override fun onCreate(savedInstanceState: Bundle?) {
    val splash = installSplashScreen()
    super.onCreate(savedInstanceState)
    link =
      when {
        savedInstanceState != null -> savedInstanceState.getString(LINK)
        // Coming back from Recents replays the link that first opened the app.
        intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0 -> null
        else -> intent.dataString
      }

    // Held for a moment at most: never until a network answers.
    val opened = android.os.SystemClock.uptimeMillis()
    splash.setKeepOnScreenCondition {
      (theme == null || container.auth.state.value == AuthState.Loading) &&
        android.os.SystemClock.uptimeMillis() - opened < SPLASH_LIMIT_MS
    }

    enableEdgeToEdge()
    setContent {
      val saved by container.prefs.theme.collectAsStateWithLifecycle(null)
      theme = saved
      val dark = (saved ?: ThemeChoice.System).isDark()
      DisposableEffect(dark) {
        val clear = android.graphics.Color.TRANSPARENT
        val bars = if (dark) SystemBarStyle.dark(clear) else SystemBarStyle.light(clear, clear)
        enableEdgeToEdge(bars, bars)
        onDispose {}
      }
      HisaabTheme(dark) { HisaabRoot(container, link, onLinkOpened = { opened -> if (link == opened) link = null }) }
    }
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    setIntent(intent)
    intent.dataString?.let { link = it }
  }

  override fun onSaveInstanceState(outState: Bundle) {
    super.onSaveInstanceState(outState)
    outState.putString(LINK, link)
  }

  private companion object {
    const val LINK = "link"
    const val SPLASH_LIMIT_MS = 1_500L
  }
}
