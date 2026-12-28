package site.hisaab.app.ui

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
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
import site.hisaab.app.ui.components.PrimaryButton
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

private enum class Tab(val route: Route, val label: String, @param:DrawableRes val icon: Int) {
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
  return (slideInHorizontally(tween(320, easing = Settle)) { direction * it / 6 } + fadeIn(tween(200)))
    .togetherWith(slideOutHorizontally(tween(320, easing = Settle)) { -direction * it / 12 } + fadeOut(tween(120)))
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

  CompositionLocalProvider(LocalUi provides ui) {
    Scaffold(
      containerColor = MaterialTheme.colorScheme.background,
      contentWindowInsets = WindowInsets(0),
      snackbarHost = { SnackbarHost(snackbar, Modifier.then(if (tab == null) Modifier.navigationBarsPadding() else Modifier).imePadding().padding(bottom = if (stack.lastOrNull().let { it is Route.Group || it is Route.Expense }) 72.dp else 0.dp)) },
      bottomBar = {
        AnimatedVisibility(
          tab != null,
          enter = expandVertically(tween(220, easing = Settle)) + fadeIn(tween(160)),
          exit = shrinkVertically(tween(180, easing = Settle)) + fadeOut(tween(90)),
        ) {
          Column {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            NavigationBar(containerColor = MaterialTheme.colorScheme.background) {
              Tab.entries.forEach { entry ->
                NavigationBarItem(
                  selected = entry == tab,
                  onClick = {
                    if (entry != tab) {
                      ui.tick()
                      ui.tab(entry.route)
                    }
                  },
                  icon = { AppIcon(entry.icon, null, size = 22.dp) },
                  label = { Text(entry.label) },
                  colors =
                    NavigationBarItemDefaults.colors(
                      selectedIconColor = MaterialTheme.colorScheme.onSurface,
                      selectedTextColor = MaterialTheme.colorScheme.onSurface,
                      unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                      unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                      indicatorColor = MaterialTheme.colorScheme.secondaryContainer,
                    ),
                )
              }
            }
          }
        }
      },
    ) { padding ->
      NavDisplay(
        backStack = stack,
        modifier = Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding),
        onBack = { ui.back() },
        entryDecorators = listOf(rememberSaveableStateHolderNavEntryDecorator(), rememberViewModelStoreNavEntryDecorator()),
        transitionSpec = {
          val key = targetState.key
          if (Tab.entries.any { it.route.toString() == key.toString() }) crossfade else slide(forward = true)
        },
        popTransitionSpec = { slide(forward = false) },
        predictivePopTransitionSpec = { slide(forward = false) },
        entryProvider =
          entryProvider<NavKey> {
            entry<Route.Home> { HomeScreen() }
            entry<Route.People> { PeopleScreen() }
            entry<Route.Activity> { ActivityScreen() }
            entry<Route.Account> { AccountScreen() }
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
