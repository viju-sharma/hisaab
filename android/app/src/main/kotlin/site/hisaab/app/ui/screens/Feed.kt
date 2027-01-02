package site.hisaab.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import site.hisaab.app.R
import site.hisaab.app.core.DeepLink
import site.hisaab.app.core.localDay
import site.hisaab.app.data.ActivityItem
import site.hisaab.app.data.Endpoints
import site.hisaab.app.ui.LocalUi
import site.hisaab.app.ui.Route
import site.hisaab.app.ui.Ui
import site.hisaab.app.ui.ago
import site.hisaab.app.ui.clock
import site.hisaab.app.ui.components.Avatar
import site.hisaab.app.ui.components.EmptyState
import site.hisaab.app.ui.components.ListRow
import site.hisaab.app.ui.components.LoadingRows
import site.hisaab.app.ui.components.LocalBarInset
import site.hisaab.app.ui.components.Skeletons
import site.hisaab.app.ui.components.Notice
import site.hisaab.app.ui.components.PanelList
import site.hisaab.app.ui.components.PrimaryButton
import site.hisaab.app.ui.components.Refreshable
import site.hisaab.app.ui.components.ScreenPadding
import site.hisaab.app.ui.components.SectionTitle
import site.hisaab.app.ui.components.TopBar
import site.hisaab.app.ui.components.bottomInset
import site.hisaab.app.ui.load
import site.hisaab.app.ui.theme.hisaab
import site.hisaab.app.ui.pretty
import site.hisaab.app.ui.rememberAction

@Composable
fun ActivityScreen() {
  val feed = load(Endpoints.activity)
  val ui = LocalUi.current
  Column(Modifier.fillMaxSize()) {
    TopBar("Activity")
    Refreshable(feed.pulling, feed::pull) {
      LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = ScreenPadding, end = ScreenPadding, top = 8.dp, bottom = ScreenPadding + LocalBarInset.current),
        verticalArrangement = Arrangement.spacedBy(16.dp),
      ) {
        if (feed.value != null && feed.staleNotice != null) item(key = "notice") { Notice(feed.staleNotice, action = "Retry", onAction = feed::retry) }
        val all = feed.value
        when {
          // Nothing saved yet: a day of the feed as a skeleton, built from the same rows.
          all == null && feed.error == null ->
            item {
              Skeletons(true) {
                Column(Modifier.semantics { contentDescription = "Loading" }) {
                  SectionTitle("Today")
                  PanelList(List(6) { it }) { ListRow(leading = { Avatar(null, null) }, title = if (it % 2 == 0) "Someone added an expense" else "Someone paid someone", subtitle = "Group name · 10:00") }
                }
              }
            }
          all == null -> item { EmptyState(R.drawable.ic_cloud_off, "Couldn't load activity", feed.error?.message.orEmpty()) { PrimaryButton("Try again", feed::retry) } }
          all.isEmpty() -> item { EmptyState(R.drawable.ic_activity, "Nothing yet", "Expenses, payments and changes in your groups show up here.") }
          else ->
            all.groupBy { it.createdAt.localDay() }.forEach { (day, items) ->
              item(key = day.toString()) {
                Column {
                  SectionTitle(day.pretty())
                  PanelList(items) { ActivityRow(it, showGroup = true, ui) }
                }
              }
            }
        }
      }
    }
  }
}

@Composable
fun ActivityRow(item: ActivityItem, showGroup: Boolean, ui: Ui) {
  val viewer = ui.repository.peek(Endpoints.home)?.viewerId
  val gone = item.type.endsWith("DELETED")
  val target =
    when {
      item.entityType.equals("expense", ignoreCase = true) && item.entityId != null && !gone -> Route.Expense(item.entityId)
      showGroup && item.groupId != null -> Route.Group(item.groupId)
      else -> null
    }
  ListRow(
    onClick = target?.let { { ui.open(it) } },
    leading = { Avatar(item.actor.name, item.actor.imageUrl) },
    title = "${if (item.actor.id == viewer) "You" else item.actor.name ?: "Someone"} ${item.summary}",
    subtitle = listOfNotNull(item.group?.name.takeIf { showGroup }, item.createdAt.clock()).joinToString(" · "),
  )
}

@Composable
fun NotificationsScreen() {
  val inbox = load(Endpoints.inbox)
  val ui = LocalUi.current
  val reading = rememberAction()
  val access = rememberNotificationAccess()
  val data = inbox.value
  Column(Modifier.fillMaxSize()) {
    TopBar("Notifications", onBack = ui::back) {
      if ((data?.unreadCount ?: 0) > 0) {
        TextButton({ reading.run { ui.repository.markAllRead() } }, enabled = !reading.busy) { Text("Mark all read") }
      }
    }
    Refreshable(inbox.pulling, inbox::pull) {
      LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = ScreenPadding, end = ScreenPadding, bottom = 24.dp + bottomInset()),
        verticalArrangement = Arrangement.spacedBy(16.dp),
      ) {
        if (!access.allowed) item(key = "ask") { NotificationPrompt(access) }
        if (data != null && inbox.staleNotice != null) item(key = "notice") { Notice(inbox.staleNotice, action = "Retry", onAction = inbox::retry) }
        when {
          data == null && inbox.error == null -> item { LoadingRows() }
          data == null -> item { EmptyState(R.drawable.ic_cloud_off, "Couldn't load notifications", inbox.error?.message.orEmpty()) { PrimaryButton("Try again", inbox::retry) } }
          data.notifications.isEmpty() -> item { EmptyState(R.drawable.ic_bell, "You're all caught up", "When someone adds an expense with you in it, or pays you back, it appears here.") }
          else ->
            item(key = "all") {
              PanelList(data.notifications) { alert ->
                val target = remember(alert.href) { alert.href?.let(DeepLink::parse)?.lastOrNull() }
                ListRow(
                  onClick = {
                    // Reading is not worth an error message if it fails; it stays unread.
                    if (alert.readAt == null) ui.markRead(alert.id)
                    if (target != null && target != Route.Home) ui.open(target)
                  },
                  title = alert.title,
                  subtitle = listOfNotNull(alert.body?.ifBlank { null }, alert.createdAt.ago()).joinToString(" · "),
                  trailing = {
                    if (alert.readAt == null) {
                      Box(Modifier.size(8.dp).clip(CircleShape).background(MaterialTheme.hisaab.text).semantics { contentDescription = "Unread" })
                    }
                  },
                )
              }
            }
        }
      }
    }
  }
}
