package site.hisaab.app.notify

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine
import site.hisaab.app.BuildConfig
import site.hisaab.app.container

/**
 * Firebase is set up by hand from build settings, so the app builds and runs without it. Until it is
 * configured, new alerts are collected by the periodic sync instead.
 */
object Push {
  val configured: Boolean
    get() =
      BuildConfig.FIREBASE_PROJECT_ID.isNotEmpty() &&
        BuildConfig.FIREBASE_APP_ID.isNotEmpty() &&
        BuildConfig.FIREBASE_API_KEY.isNotEmpty()

  fun start(context: Context) {
    if (!configured || FirebaseApp.getApps(context).isNotEmpty()) return
    FirebaseApp.initializeApp(
      context,
      FirebaseOptions.Builder()
        .setProjectId(BuildConfig.FIREBASE_PROJECT_ID)
        .setApplicationId(BuildConfig.FIREBASE_APP_ID)
        .setApiKey(BuildConfig.FIREBASE_API_KEY)
        .setGcmSenderId(BuildConfig.FIREBASE_SENDER_ID.ifEmpty { null })
        .build(),
    )
  }

  /** Null when push is not set up or Play services cannot provide a token. */
  suspend fun token(): String? {
    if (!configured) return null
    return suspendCancellableCoroutine { continuation ->
      FirebaseMessaging.getInstance().token.addOnCompleteListener { task ->
        if (continuation.isActive) continuation.resume(if (task.isSuccessful) task.result else null)
      }
    }
  }
}

class PushService : FirebaseMessagingService() {
  override fun onNewToken(token: String) = container.registerForPush()

  override fun onMessageReceived(message: RemoteMessage) {
    val data = message.data
    val title = data["title"]?.ifBlank { null } ?: return
    val tag = data["tag"].orEmpty().ifEmpty { message.messageId.orEmpty() }
    container.notifier.show(title, data["body"], data["href"], tag, Notifier.Channel.of(tag))
    container.refreshAfterPush(data["href"])
  }
}
