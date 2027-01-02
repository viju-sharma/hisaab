package site.hisaab.app.ui

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import kotlinx.coroutines.launch
import site.hisaab.app.BuildConfig
import site.hisaab.app.Container
import site.hisaab.app.R
import site.hisaab.app.auth.AuthState
import site.hisaab.app.core.DeepLink
import site.hisaab.app.data.Endpoints
import site.hisaab.app.ui.components.AppIcon
import site.hisaab.app.ui.components.Confirm
import site.hisaab.app.ui.components.EmptyState
import site.hisaab.app.ui.components.LocalBarInset
import site.hisaab.app.ui.components.LocalSharedScope
import site.hisaab.app.ui.components.LocalSheetDepth
import site.hisaab.app.ui.components.PrimaryButton
import site.hisaab.app.ui.components.SheetDepth
import site.hisaab.app.ui.components.bottomInset
import site.hisaab.app.ui.components.edge
import site.hisaab.app.ui.components.glass
import site.hisaab.app.ui.components.recede
import site.hisaab.app.ui.screens.AccountScreen
import site.hisaab.app.ui.screens.ActivityScreen
import site.hisaab.app.ui.screens.ExpenseFormScreen
import site.hisaab.app.ui.screens.ExpenseScreen
import site.hisaab.app.ui.screens.GroupFormScreen
import site.hisaab.app.ui.screens.GroupScreen
import site.hisaab.app.ui.screens.GroupSettingsScreen
import site.hisaab.app.ui.screens.HomeScreen
import site.hisaab.app.ui.screens.JoinScreen
import site.hisaab.app.ui.screens.NotificationsScreen
import site.hisaab.app.ui.screens.PeopleScreen
import site.hisaab.app.ui.screens.RecurringFormScreen
import site.hisaab.app.ui.screens.RecurringScreen
import site.hisaab.app.ui.screens.SettleScreen
import site.hisaab.app.ui.screens.SignInScreen
import site.hisaab.app.ui.theme.Settle
import site.hisaab.app.ui.theme.Type
import site.hisaab.app.ui.theme.hisaab

internal enum class Tab(val route: Route, val label: String, @param:DrawableRes val icon: Int) {
  Home(Route.Home, "Groups", R.drawable.ic_house),
  People(Route.People, "People", R.drawable.ic_users),
  Activity(Route.Activity, "Activity", R.drawable.ic_activity),
  Account(Route.Account, "Account", R.drawable.ic_user),
}

@Composable
fun HisaabRoot(container: Container, link: String?, onLinkOpened: (String) -> Unit) {
  val auth by container.auth.state.collectAsStateWithLifecycle()
  val owner by container.prefs.owner.collectAsStateWithLifecycle(null)

  Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
    when (val state = auth) {
      AuthState.Loading -> Unit
      AuthState.SignedOut -> SignInScreen()
      AuthState.Unreachable ->
        Box(Modifier.fillMaxSize().systemBarsPadding(), contentAlignment = Alignment.Center) {
          EmptyState(R.drawable.ic_cloud_off, "Can't reach Hisaab", "You need a connection to sign in the first time. After that the app works offline too.") {
            PrimaryButton("Try again", container.auth::retry)
          }
        }
      is AuthState.SignedIn ->
        // Not before the last person's data has been cleared from this phone.
        if (owner == state.userId) SignedIn(container, link, onLinkOpened)
    }
  }
}

private fun slide(forward: Boolean): ContentTransform {
  val direction = if (forward) 1 else -1
  return (slideInHorizontally(tween(450, easing = Settle)) { direction * it / 6 } + fadeIn(tween(200)))
    .togetherWith(slideOutHorizontally(tween(450, easing = Settle)) { -direction * it / 12 } + fadeOut(tween(120)))
}

private val crossfade: ContentTransform
  get() = fadeIn(tween(160)) togetherWith fadeOut(tween(90))

@Composable
private fun SignedIn(container: Container, link: String?, onLinkOpened: (String) -> Unit) {
  val stack = rememberNavBackStack(Route.Home)
  val snackbar = remember { SnackbarHostState() }
  val haptics = LocalHapticFeedback.current
  val ui = remember(container, stack, snackbar) { Ui(container, stack, snackbar, haptics) }
  val home by remember { container.repository.observe(Endpoints.home) }.collectAsStateWithLifecycle(null)

  LaunchedEffect(link) {
    if (link != null) {
      val target = DeepLink.parse(link)
      if (target == null) ui.say("That link doesn't open anything in Hisaab.") else ui.reset(target)
      // Named, because another link may have arrived while this one was opening.
      onLinkOpened(link)
    }
  }

  if ((home?.minAndroidVersion ?: 0) > BuildConfig.VERSION_CODE) {
    UpdateRequired()
    return
  }

  val sessionEnded by container.sessionEnded.collectAsStateWithLifecycle()
  var later by rememberSaveable { mutableStateOf(false) }
  if (sessionEnded && !later) {
    Confirm(
      "Your session has ended",
      "Sign in again to carry on. Anything not sent yet is kept, and goes out once you're back in.",
      confirm = "Sign in",
      onConfirm = { container.scope.launch { container.signInAgain() } },
      onDismiss = { later = true },
      danger = false,
    )
  }

  val top = stack.lastOrNull()
  val tab = Tab.entries.find { it.route == top }
  BackHandler(enabled = stack.size > 1) { ui.back() }

  // Stack recede: while a sheet is open the whole screen steps back behind it.
  val depth = remember { SheetDepth() }
  val recede by animateFloatAsState(if (depth.count > 0) 1f else 0f, tween(550, easing = Settle), label = "recede")
  // Black shows round the screen as it steps back. (Not while it is still: that would overdraw.)
  val barInset = BAR_HEIGHT + BAR_MARGIN * 2 + bottomInset()

  CompositionLocalProvider(LocalUi provides ui, LocalSheetDepth provides depth) {
    Box(Modifier.fillMaxSize().background(lerp(MaterialTheme.hisaab.page, Color.Black, recede))) {
      Scaffold(
        modifier = Modifier.recede { recede },
        containerColor = MaterialTheme.hisaab.page,
        contentWindowInsets = WindowInsets(0),
        snackbarHost = {
          val lift = if (tab != null) barInset - bottomInset() else if (top is Route.Group || top is Route.Expense) 72.dp else 0.dp
          SnackbarHost(snackbar, Modifier.navigationBarsPadding().imePadding().padding(bottom = lift)) { data ->
            // A message floats, so it is glass like the bar.
            Snackbar(
              data,
              modifier = Modifier.border(1.dp, edge(), MaterialTheme.shapes.medium),
              shape = MaterialTheme.shapes.medium,
              containerColor = MaterialTheme.hisaab.sheetSolid,
              contentColor = MaterialTheme.hisaab.text,
              actionColor = MaterialTheme.hisaab.text,
              dismissActionContentColor = MaterialTheme.hisaab.textDim,
            )
          }
        },
      ) { padding ->
        // Nothing sits in the Scaffold's own bars, so this is zero; the floating bar is drawn below.
        Box(Modifier.fillMaxSize().padding(padding)) {
          Screens(stack, ui, barInset)
          BottomBar(
            tab,
            onPick = { entry ->
              if (entry != tab) {
                ui.tick()
                ui.tab(entry.route)
              }
            },
            Modifier.align(Alignment.BottomCenter),
          )
        }
      }
    }
  }
}

private val BAR_HEIGHT = 64.dp
private val BAR_MARGIN = 16.dp

/** A tab's screen, told how much of its foot the floating bar covers. */
@Composable
private fun Tabbed(inset: Dp, content: @Composable () -> Unit) {
  CompositionLocalProvider(LocalBarInset provides inset, content = content)
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun Screens(stack: List<NavKey>, ui: Ui, barInset: Dp) {
  // Lets a group's mark and name, and an expense's name, travel from a row to the next screen.
  SharedTransitionLayout(Modifier.fillMaxSize()) {
    CompositionLocalProvider(LocalSharedScope provides this) {
      NavDisplay(
        backStack = stack,
        modifier = Modifier.fillMaxSize(),
        onBack = { ui.back() },
        entryDecorators = listOf(rememberSaveableStateHolderNavEntryDecorator(), rememberViewModelStoreNavEntryDecorator()),
        sharedTransitionScope = this,
        transitionSpec = {
          val key = targetState.key
          if (Tab.entries.any { it.route.toString() == key.toString() }) crossfade else slide(forward = true)
        },
        popTransitionSpec = { slide(forward = false) },
        predictivePopTransitionSpec = { slide(forward = false) },
        entryProvider =
          entryProvider<NavKey> {
            entry<Route.Home> { Tabbed(barInset) { HomeScreen() } }
            entry<Route.People> { Tabbed(barInset) { PeopleScreen() } }
            entry<Route.Activity> { Tabbed(barInset) { ActivityScreen() } }
            entry<Route.Account> { Tabbed(barInset) { AccountScreen() } }
            entry<Route.Notifications> { NotificationsScreen() }
            entry<Route.Join> { JoinScreen(it.code) }
            entry<Route.Group> { GroupScreen(it.id, it.tab) }
            entry<Route.GroupSettings> { GroupSettingsScreen(it.id) }
            entry<Route.GroupForm> { GroupFormScreen(it.id) }
            entry<Route.Recurring> { RecurringScreen(it.groupId) }
            entry<Route.RecurringForm> { RecurringFormScreen(it.groupId) }
            entry<Route.Expense> { ExpenseScreen(it.id) }
            entry<Route.ExpenseForm> { ExpenseFormScreen(it.groupId, it.expenseId) }
            entry<Route.Settle> { SettleScreen(it) }
          },
      )
    }
  }
}

/**
 * The floating bar: glass, with a pill in the text colour that slides to the tab in use. It leaves
 * downwards on screens that are not tabs.
 */
@Composable
internal fun BottomBar(current: Tab?, onPick: (Tab) -> Unit, modifier: Modifier = Modifier) {
  val colors = MaterialTheme.hisaab
  // The last tab, so the pill stays put while the bar slides away.
  var shown by remember { mutableStateOf(current ?: Tab.Home) }
  if (current != null && current != shown) shown = current
  AnimatedVisibility(
    current != null,
    modifier,
    enter = slideInVertically(tween(450, easing = Settle)) { it } + fadeIn(tween(300)),
    exit = slideOutVertically(tween(450, easing = Settle)) { it } + fadeOut(tween(300)),
  ) {
    val at by animateFloatAsState(shown.ordinal.toFloat(), tween(500, easing = Settle), label = "pill")
    val shape = MaterialTheme.shapes.extraLarge
    val way = if (LocalLayoutDirection.current == LayoutDirection.Rtl) -1 else 1
    Box(
      Modifier.navigationBarsPadding()
        .padding(BAR_MARGIN)
        .widthIn(max = 480.dp)
        .fillMaxWidth()
        .heightIn(min = BAR_HEIGHT)
        .glass(shape, colors.barSolid)
        .padding(8.dp)
    ) {
      Box(Modifier.matchParentSize()) {
        Box(
          Modifier.fillMaxHeight()
            .fillMaxWidth(1f / Tab.entries.size)
            .graphicsLayer { translationX = at * size.width * way }
            .clip(CircleShape)
            .background(colors.text)
        )
      }
      Row(Modifier.selectableGroup()) {
        Tab.entries.forEach { entry ->
          val on = entry == shown
          val ink by animateColorAsState(if (on) colors.page else colors.textDim, tween(300), label = "tab")
          Column(
            Modifier.weight(1f).clip(CircleShape).selectable(on, role = Role.Tab) { onPick(entry) }.heightIn(min = 48.dp).padding(horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
          ) {
            AppIcon(entry.icon, null, tint = ink)
            // Four labels share one row, so they stop growing at 130%: past that they would be
            // cut short on a narrow phone. Everything else in the app follows the text size fully.
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, density.fontScale.coerceAtMost(1.3f))) {
              Text(entry.label, style = Type.captionStrong, color = ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
          }
        }
      }
    }
  }
}

@Composable
private fun UpdateRequired() {
  val context = LocalContext.current
  var failed by rememberSaveable { mutableStateOf(false) }
  Box(Modifier.fillMaxSize().systemBarsPadding(), contentAlignment = Alignment.Center) {
    EmptyState(
      R.drawable.ic_download,
      "Time to update",
      if (failed) "Search for Hisaab in the Play Store to update." else "This version of Hisaab is too old to work safely with your groups.",
    ) {
      PrimaryButton("Update", {
        try {
          context.startActivity(Intent(Intent.ACTION_VIEW, "https://play.google.com/store/apps/details?id=site.hisaab.app".toUri()))
        } catch (_: android.content.ActivityNotFoundException) {
          failed = true
        }
      })
    }
  }
}
