package site.hisaab.app.data

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.flow.first
import site.hisaab.app.container
import site.hisaab.app.notify.Notifier
import site.hisaab.app.notify.Push

private val online = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()

object Sync {
  /** Sends what is waiting as soon as there is a connection, even if the app has been closed. */
  fun sendSoon(context: Context) {
    WorkManager.getInstance(context)
      .enqueueUniqueWork(
        "outbox",
        // Appended, so an entry added while a run is finishing still gets its own.
        ExistingWorkPolicy.APPEND_OR_REPLACE,
        OneTimeWorkRequestBuilder<SendWorker>()
          .setConstraints(online)
          .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.SECONDS)
          .build(),
      )
  }

  fun keepFresh(context: Context) {
    WorkManager.getInstance(context)
      .enqueueUniquePeriodicWork(
        "refresh",
        ExistingPeriodicWorkPolicy.UPDATE,
        PeriodicWorkRequestBuilder<RefreshWorker>(if (Push.configured) 6 * 60L else 15L, TimeUnit.MINUTES)
          .setConstraints(online)
          .build(),
      )
  }

  fun stop(context: Context) {
    WorkManager.getInstance(context).apply {
      cancelUniqueWork("outbox")
      cancelUniqueWork("refresh")
    }
  }
}

class SendWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
  override suspend fun doWork(): Result {
    val container = applicationContext.container
    if (container.prefs.owner.first() == null) return Result.success()
    return if (container.repository.flush()) Result.success() else Result.retry()
  }
}

class RefreshWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
  override suspend fun doWork(): Result {
    val container = applicationContext.container
    if (container.prefs.owner.first() == null) return Result.success()
    return try {
      container.repository.flush()
      container.repository.refresh(Endpoints.home)
      container.repository.refresh(Endpoints.inbox)
      if (!Push.configured) announceNew(container.prefs, container.repository, container.notifier)
      Result.success()
    } catch (error: ApiException) {
      if (error.problem.worthRetrying) Result.retry() else Result.success()
    }
  }

  companion object {
    /** Unread alerts newer than the last one announced. The first run only sets the mark. */
    suspend fun announceNew(prefs: Prefs, repository: Repository, notifier: Notifier) {
      val inbox = repository.observe(Endpoints.inbox).first() ?: return
      val newest = inbox.notifications.maxOfOrNull { it.createdAt.toEpochMilli() } ?: 0L
      val last = prefs.lastAlertAt()
      prefs.setLastAlertAt(maxOf(newest, last ?: 0L))
      if (last == null) return
      inbox.notifications
        .filter { it.readAt == null && it.createdAt.toEpochMilli() > last }
        .take(5)
        .forEach { notifier.show(it.title, it.body, it.href, "alert-${it.id}", Notifier.Channel.of(it.type)) }
    }
  }
}
