package site.hisaab.app

import android.app.Application
import android.content.Context
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import androidx.room.Room
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.request.crossfade
import com.clerk.api.Clerk
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.JsonPrimitive
import site.hisaab.app.auth.Auth
import site.hisaab.app.auth.AuthState
import site.hisaab.app.core.DeepLink
import site.hisaab.app.data.Api
import site.hisaab.app.data.ApiException
import site.hisaab.app.data.Endpoint
import site.hisaab.app.data.Endpoints
import site.hisaab.app.data.Prefs
import site.hisaab.app.data.Problem
import site.hisaab.app.data.Repository
import site.hisaab.app.data.StoreDatabase
import site.hisaab.app.data.Sync
import site.hisaab.app.notify.Notifier
import site.hisaab.app.notify.Push
import site.hisaab.app.ui.Route

class HisaabApp : Application(), SingletonImageLoader.Factory {
  lateinit var container: Container
    private set

  override fun onCreate() {
    super.onCreate()
    if (BuildConfig.CLERK_KEY.isNotEmpty()) Clerk.initialize(this, BuildConfig.CLERK_KEY)
    container = Container(this)
    container.start()
  }

  override fun newImageLoader(context: Context) = ImageLoader.Builder(context).crossfade(true).build()
}

val Context.container: Container
  get() = (applicationContext as HisaabApp).container

/** Everything that lives as long as the process, built once and passed by hand. */
class Container(private val app: Application) {
  val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
  val prefs = Prefs(app)
  val notifier = Notifier(app)
  val auth = Auth(scope, prefs)
  private val dao = Room.databaseBuilder(app, StoreDatabase::class.java, "hisaab.db").build().dao()
  private val api = Api(BuildConfig.API_URL, auth, BuildConfig.VERSION_NAME)
  val sessionEnded: StateFlow<Boolean> = api.sessionEnded
  val repository =
    Repository(
      api = api,
      dao = dao,
      scope = scope,
      scheduleSend = { Sync.sendSoon(app) },
    )
  private val ownership = Mutex()

  fun start() {
    notifier.createChannels()
    Push.start(app)
    scope.launch {
      auth.state.collectLatest { state -> if (state is AuthState.SignedIn) claim(state.userId) }
    }
    ProcessLifecycleOwner.get()
      .lifecycle
      .addObserver(
        object : DefaultLifecycleObserver {
          override fun onStart(owner: LifecycleOwner) {
            scope.launch { if (prefs.owner.first() != null) repository.flush() }
          }
        }
      )
  }

  /** One person's data is never shown to another who signs in on the same phone. */
  private suspend fun claim(userId: String) = ownership.withLock {
    val previous = prefs.owner.first()
    if (previous != userId) {
      if (previous != null) wipe()
      prefs.setOwner(userId)
      // Everything from here on is news; what came before is not.
      prefs.setLastAlertAt(System.currentTimeMillis())
    }
    Sync.keepFresh(app)
    registerForPush()
    // Whatever waited for them to sign in again.
    scope.launch { repository.flush() }
  }

  fun registerForPush() {
    scope.launch {
      if (prefs.owner.first() == null || !notifier.allowed()) return@launch
      Push.register()
      prefs.pushId()?.let { sendPushId(it) }
    }
  }

  fun savePushId(id: String) {
    scope.launch {
      prefs.setPushId(id)
      if (prefs.owner.first() != null && notifier.allowed()) sendPushId(id)
    }
  }

  private suspend fun sendPushId(id: String) {
    try {
      repository.registerDevice(id)
    } catch (_: ApiException) {
      // Tried again on the next start.
    }
  }

  fun refreshAfterPush(href: String?) {
    val groupId = href?.let(DeepLink::parse)?.firstNotNullOfOrNull { (it as? Route.Group)?.id }
    val stale: List<Endpoint<*>> =
      listOf(Endpoints.home, Endpoints.inbox) +
        if (groupId == null) emptyList() else listOf(Endpoints.group(groupId), Endpoints.ledger(groupId))
    stale.forEach { endpoint ->
      scope.launch {
        try {
          repository.refresh(endpoint)
        } catch (_: ApiException) {}
      }
    }
  }

  /** The phone stops receiving this person's notifications before their session goes. */
  suspend fun signOut() {
    prefs.pushId()?.let { id ->
      try {
        repository.removeDevice(id)
      } catch (_: ApiException) {}
    }
    auth.signOut()
    wipe()
  }

  /**
   * Back to the sign-in screen, keeping this phone's copy and anything not sent yet. The same person
   * signing in again carries on where they were; [claim] clears it for anyone else.
   */
  suspend fun signInAgain() {
    auth.signOut()
    api.sessionEnded.value = false
  }

  /** Clerk holds the name; our own row is set too, so groups see it without waiting for a webhook. */
  suspend fun rename(name: String) {
    auth.rename(name)?.let { throw ApiException(Problem.Rejected, it) }
    repository.setPreference("name", JsonPrimitive(name))
  }

  suspend fun deleteAccount(): String? {
    val problem = auth.deleteAccount()
    if (problem == null) wipe()
    return problem
  }

  private suspend fun wipe() {
    Sync.stop(app)
    notifier.clear()
    repository.clear()
    prefs.clearPersonal()
  }
}
