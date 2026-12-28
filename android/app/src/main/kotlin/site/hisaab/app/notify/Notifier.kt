package site.hisaab.app.notify

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import site.hisaab.app.MainActivity
import site.hisaab.app.R

class Notifier(private val context: Context) {
  private val manager = NotificationManagerCompat.from(context)

  /** Separate channels, so someone can mute comments and still hear about payments. */
  enum class Channel(val id: String, val label: Int, val description: Int, val importance: Int) {
    Expenses("expenses", R.string.channel_expenses, R.string.channel_expenses_about, NotificationManager.IMPORTANCE_DEFAULT),
    Payments("payments", R.string.channel_payments, R.string.channel_payments_about, NotificationManager.IMPORTANCE_HIGH),
    Comments("comments", R.string.channel_comments, R.string.channel_comments_about, NotificationManager.IMPORTANCE_DEFAULT),
    Reminders("reminders", R.string.channel_reminders, R.string.channel_reminders_about, NotificationManager.IMPORTANCE_DEFAULT),
    Groups("groups", R.string.channel_groups, R.string.channel_groups_about, NotificationManager.IMPORTANCE_LOW);

    companion object {
      /** From a push tag such as `settlement-…` or an event type such as `SETTLEMENT_RECORDED`. */
      fun of(kind: String): Channel {
        val key = kind.lowercase()
        return when {
          key.startsWith("settlement") -> Payments
          key.startsWith("comment") -> Comments
          key.startsWith("reminder") || key.startsWith("payment_reminder") -> Reminders
          key.startsWith("group") || key.startsWith("member") || key.startsWith("invite") -> Groups
          else -> Expenses
        }
      }
    }
  }

  fun createChannels() {
    context
      .getSystemService(NotificationManager::class.java)
      .createNotificationChannels(
        Channel.entries.map { channel ->
          NotificationChannel(channel.id, context.getString(channel.label), channel.importance).apply {
            description = context.getString(channel.description)
          }
        }
      )
  }

  fun allowed(): Boolean =
    manager.areNotificationsEnabled() &&
      (Build.VERSION.SDK_INT < 33 ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
          PackageManager.PERMISSION_GRANTED)

  /** The tag makes a newer notification about the same thing replace the older one. */
  @SuppressLint("MissingPermission")
  fun show(title: String, body: String?, href: String?, tag: String, channel: Channel) {
    if (!allowed()) return
    val open =
      Intent(context, MainActivity::class.java)
        .setAction(Intent.ACTION_VIEW)
        .setData((href?.takeIf { it.startsWith("/") } ?: "/notifications").let { "hisaab:/$it".toUri() })
        .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
    val tap =
      PendingIntent.getActivity(
        context,
        tag.hashCode(),
        open,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )
    val notification =
      NotificationCompat.Builder(context, channel.id)
        .setSmallIcon(R.drawable.ic_notification)
        .setColor(context.getColor(R.color.marigold))
        .setContentTitle(title)
        .setContentText(body?.ifBlank { null })
        .setStyle(NotificationCompat.BigTextStyle().bigText(body?.ifBlank { null }))
        .setContentIntent(tap)
        .setAutoCancel(true)
        .setGroup(channel.id)
        .setCategory(
          if (channel == Channel.Comments) NotificationCompat.CATEGORY_MESSAGE
          else NotificationCompat.CATEGORY_SOCIAL
        )
        // Amounts stay off a locked screen.
        .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
        .build()
    manager.notify(tag, 0, notification)
  }

  fun clear() = manager.cancelAll()
}
