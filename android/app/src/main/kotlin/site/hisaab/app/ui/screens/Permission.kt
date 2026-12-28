package site.hisaab.app.ui.screens

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LifecycleResumeEffect
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import site.hisaab.app.R
import site.hisaab.app.ui.LocalUi
import site.hisaab.app.ui.components.Notice

/** Whether notifications can be shown, and the one thing to do if they cannot. */
class NotificationAccess(val allowed: Boolean, val ask: () -> Unit)

@Composable
fun rememberNotificationAccess(): NotificationAccess {
  val container = LocalUi.current.container
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  var allowed by remember { mutableStateOf(container.notifier.allowed()) }
  LifecycleResumeEffect(Unit) {
    val now = container.notifier.allowed()
    if (now && !allowed) container.registerForPush()
    allowed = now
    onPauseOrDispose {}
  }
  val request =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
      allowed = container.notifier.allowed()
      if (granted) container.registerForPush()
    }
  return NotificationAccess(allowed) {
    scope.launch {
      // The system shows its question once or twice, then never again: after that, settings.
      if (Build.VERSION.SDK_INT >= 33 && !container.prefs.askedForNotifications.first()) {
        container.prefs.setAskedForNotifications()
        request.launch(Manifest.permission.POST_NOTIFICATIONS)
      } else {
        context.startActivity(
          Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        )
      }
    }
  }
}

/** Asked for where the reason is obvious, not on first launch. */
@Composable
fun NotificationPrompt(access: NotificationAccess) {
  Notice(
    if (access.allowed) null else "Hear about new expenses and payments as they happen.",
    icon = R.drawable.ic_bell,
    action = "Turn on",
    onAction = access.ask,
  )
}

/** Once someone has a group with other people in it, notifications are worth asking about. */
@Composable
fun AskOnce(worthIt: Boolean) {
  val container = LocalUi.current.container
  val access = rememberNotificationAccess()
  LaunchedEffect(worthIt, access.allowed) {
    if (worthIt && !access.allowed && Build.VERSION.SDK_INT >= 33 && !container.prefs.askedForNotifications.first()) access.ask()
  }
}
