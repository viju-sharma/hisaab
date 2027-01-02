package site.hisaab.app.ui

import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation3.runtime.NavKey
import java.time.Instant
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import site.hisaab.app.Container
import site.hisaab.app.core.localDay
import site.hisaab.app.data.ApiException
import site.hisaab.app.data.Endpoint
import site.hisaab.app.data.Problem

/** What every screen can reach: the data, the way around, and a place to say what happened. */
@Stable
class Ui(
  val container: Container,
  private val stack: MutableList<NavKey>,
  val snackbar: SnackbarHostState,
  private val haptics: HapticFeedback,
) {
  val repository = container.repository

  fun open(route: Route) {
    // A double tap must not open the same screen twice.
    if (stack.lastOrNull() != route) stack.add(route)
  }

  fun back() {
    if (stack.size > 1) stack.removeAt(stack.lastIndex)
  }

  /** Back to an earlier screen, for when the ones above it no longer make sense. */
  fun backTo(keep: (Route) -> Boolean) {
    val index = stack.indexOfLast { keep(it as Route) }.coerceAtLeast(0)
    while (stack.size > index + 1) stack.removeAt(stack.lastIndex)
  }

  fun reset(routes: List<Route>) {
    if (stack.toList() == routes) return
    stack.addAll(0, routes)
    while (stack.size > routes.size) stack.removeAt(stack.lastIndex)
  }

  /** Home always sits underneath the other tabs, so Back leads to it. */
  fun tab(route: Route) = reset(if (route == Route.Home) listOf(route) else listOf(Route.Home, route))

  fun say(message: String, action: String? = null, onAction: () -> Unit = {}) {
    container.scope.launch(Dispatchers.Main) {
      snackbar.currentSnackbarData?.dismiss()
      val duration = if (action == null) SnackbarDuration.Short else SnackbarDuration.Long
      if (snackbar.showSnackbar(message, action, duration = duration) == SnackbarResult.ActionPerformed) onAction()
    }
  }

  /** Not worth an error if it fails: the notification simply stays unread. */
  fun markRead(id: String) {
    container.scope.launch {
      try {
        repository.markRead(id)
      } catch (_: ApiException) {}
    }
  }

  fun confirmFeel() = haptics.performHapticFeedback(HapticFeedbackType.Confirm)

  fun rejectFeel() = haptics.performHapticFeedback(HapticFeedbackType.Reject)

  fun tick() = haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)

  /** The start of a press that has to be held. */
  fun pressFeel() = haptics.performHapticFeedback(HapticFeedbackType.ContextClick)
}

val LocalUi = staticCompositionLocalOf<Ui> { error("No Ui") }

/** What a screen knows about one piece of data. */
@Stable
class Loaded<T>(initial: T?) {
  var value by mutableStateOf(initial)
    internal set

  var error by mutableStateOf<ApiException?>(null)
    internal set

  /** Only for a refresh the user asked for; the quiet ones do not spin. */
  var pulling by mutableStateOf(false)
    internal set

  internal var reload: (Boolean) -> Unit = {}

  fun pull() = reload(true)

  fun retry() = reload(false)

  /** Said above data that is still worth reading. */
  val staleNotice: String?
    get() =
      error?.let {
        when (it.problem) {
          Problem.Offline -> "You're offline. Showing what was saved on this phone."
          Problem.Server -> "Couldn't refresh just now. Showing what was saved on this phone."
          else -> it.message
        }
      }
}

/** Draws the saved copy at once, then brings it up to date each time the screen comes back. */
@Composable
fun <T> load(endpoint: Endpoint<T>): Loaded<T> {
  val repository = LocalUi.current.repository
  val state = remember(endpoint.path) { Loaded(repository.peek(endpoint)) }
  val scope = rememberCoroutineScope()
  val owner = LocalLifecycleOwner.current

  LaunchedEffect(endpoint.path) { repository.observe(endpoint).collect { state.value = it } }
  LaunchedEffect(endpoint.path, owner) {
    suspend fun run() {
      state.error =
        try {
          repository.refresh(endpoint)
          null
        } catch (error: ApiException) {
          error
        }
    }
    state.reload = { asked ->
      scope.launch {
        if (asked) state.pulling = true
        try {
          run()
        } finally {
          if (asked) state.pulling = false
        }
      }
    }
    owner.repeatOnLifecycle(Lifecycle.State.RESUMED) { run() }
  }
  return state
}

/** One change at a time, with the button showing it. */
@Stable
class Action(private val ui: Ui, private val scope: CoroutineScope) {
  var busy by mutableStateOf(false)
    private set

  private var job: Job? = null

  /**
   * Runs in the app's scope: leaving the screen does not abandon a change half made. A failure is
   * said out loud unless the caller has something better to do with it.
   */
  fun run(onError: ((ApiException) -> Boolean)? = null, onDone: () -> Unit = {}, work: suspend () -> Unit) {
    if (busy) return
    busy = true
    job =
      scope.launch {
        val failure =
          try {
            work()
            null
          } catch (error: ApiException) {
            error
          }
        withContext(Dispatchers.Main) {
          busy = false
          if (failure == null) {
            ui.confirmFeel()
            onDone()
          } else {
            ui.rejectFeel()
            if (onError?.invoke(failure) != true) ui.say(failure.message.orEmpty())
          }
        }
      }
  }
}

@Composable
fun rememberAction(): Action {
  val ui = LocalUi.current
  return remember(ui) { Action(ui, ui.container.scope) }
}

@Composable
fun <T> kotlinx.coroutines.flow.Flow<T>.asState(initial: T): T {
  val value by collectAsStateWithLifecycle(initial)
  return value
}

private val DAY = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH)
private val DAY_YEAR = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH)

fun LocalDate.pretty(today: LocalDate = LocalDate.now()): String =
  when (this) {
    today -> "Today"
    today.minusDays(1) -> "Yesterday"
    today.plusDays(1) -> "Tomorrow"
    else -> format(if (year == today.year) DAY else DAY_YEAR)
  }

fun Instant.ago(now: Instant = Instant.now()): String {
  val minutes = ChronoUnit.MINUTES.between(this, now)
  return when {
    minutes < 1 -> "just now"
    minutes < 60 -> "$minutes min ago"
    minutes < 24 * 60 -> "${minutes / 60} hr ago"
    else -> localDay().pretty()
  }
}

/** The time of day, following the phone's 12 or 24 hour setting. */
@Composable
fun Instant.clock(): String = android.text.format.DateFormat.getTimeFormat(androidx.compose.ui.platform.LocalContext.current).format(java.util.Date.from(this))
