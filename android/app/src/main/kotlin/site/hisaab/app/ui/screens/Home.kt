package site.hisaab.app.ui.screens

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import site.hisaab.app.R
import site.hisaab.app.core.Money
import site.hisaab.app.data.Endpoints
import site.hisaab.app.data.GroupSummary
import site.hisaab.app.ui.LocalUi
import site.hisaab.app.ui.Route
import site.hisaab.app.ui.asState
import site.hisaab.app.ui.components.AppIcon
import site.hisaab.app.ui.components.BalanceText
import site.hisaab.app.ui.components.EmptyState
import site.hisaab.app.ui.components.GroupMark
import site.hisaab.app.ui.components.ListRow
import site.hisaab.app.ui.components.LoadingRows
import site.hisaab.app.ui.components.Notice
import site.hisaab.app.ui.components.PanelList
import site.hisaab.app.ui.components.PrimaryButton
import site.hisaab.app.ui.components.Refreshable
import site.hisaab.app.ui.components.ScreenPadding
import site.hisaab.app.ui.components.SecondaryButton
import site.hisaab.app.ui.components.SectionTitle
import site.hisaab.app.ui.components.TopBar
import site.hisaab.app.ui.load
import site.hisaab.app.ui.theme.money

@Composable
fun HomeScreen() {
  val ui = LocalUi.current
  val home = load(Endpoints.home)
  val waiting = ui.repository.outbox.asState(emptyList())
  val data = home.value
  var showArchived by rememberSaveable { mutableStateOf(false) }

  Column(Modifier.fillMaxSize()) {
    TopBar("Hisaab") {
      val unread = data?.unreadCount ?: 0
      IconButton({ ui.open(Route.Notifications) }) {
        BadgedBox({ if (unread > 0) Badge(containerColor = MaterialTheme.colorScheme.error, contentColor = MaterialTheme.colorScheme.onError) { Text(if (unread > 99) "99+" else "$unread") } }) {
          AppIcon(R.drawable.ic_bell, if (unread > 0) "Notifications, $unread unread" else "Notifications", size = 22.dp)
        }
      }
    }
    Refreshable(home.pulling, home::pull) {
      LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = ScreenPadding, end = ScreenPadding, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
      ) {
        if (data == null) {
          item {
            if (home.error == null) LoadingRows()
            else EmptyState(R.drawable.ic_cloud_off, "Couldn't load your groups", home.error?.message.orEmpty()) { PrimaryButton("Try again", home::retry) }
          }
          return@LazyColumn
        }
        val live = data.groups.filter { it.archivedAt == null }
        val archived = data.groups.filter { it.archivedAt != null }

        item(key = "top") {
          Column(Modifier.animateContentSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Notice(home.staleNotice, action = "Retry", onAction = home::retry)
            val failed = waiting.count { it.failure != null }
            Notice(
              when {
                failed > 0 -> "$failed ${if (failed == 1) "entry" else "entries"} couldn't be saved. Open the group to see why."
                waiting.isNotEmpty() -> "${waiting.size} ${if (waiting.size == 1) "entry is" else "entries are"} waiting for a connection."
                else -> null
              },
              icon = if (failed > 0) R.drawable.ic_alert else R.drawable.ic_clock,
            )
            if (live.isNotEmpty()) Totals(live)
          }
        }
        if (live.isEmpty()) {
          item {
            EmptyState(
              R.drawable.ic_users,
              if (archived.isEmpty()) "Start with a group" else "No active groups",
              "A flat, a trip, a dinner. Add the people and Hisaab keeps track of who owes whom.",
            ) {
              Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                PrimaryButton("Create a group", { ui.open(Route.GroupForm(null)) }, Modifier.fillMaxWidth())
                SecondaryButton("Join with a code", { ui.open(Route.Join(null)) }, Modifier.fillMaxWidth())
              }
            }
          }
        } else {
          item(key = "groups") {
            Column {
              SectionTitle("Groups")
              PanelList(live) { GroupRow(it) { ui.open(Route.Group(it.id)) } }
            }
          }
          item(key = "actions") {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
              SecondaryButton("New group", { ui.open(Route.GroupForm(null)) }, Modifier.weight(1f), icon = R.drawable.ic_plus)
              SecondaryButton("Join", { ui.open(Route.Join(null)) }, Modifier.weight(1f), icon = R.drawable.ic_link)
            }
          }
        }
        if (archived.isNotEmpty()) {
          item(key = "archived") {
            Column(Modifier.animateContentSize()) {
              SectionTitle("Archived") {
                TextButton({ showArchived = !showArchived }) { Text(if (showArchived) "Hide" else "Show ${archived.size}") }
              }
              if (showArchived) PanelList(archived) { GroupRow(it) { ui.open(Route.Group(it.id)) } }
            }
          }
        }
      }
    }
  }
}

/** One line per currency: amounts in different currencies are never added together. */
@Composable
private fun Totals(groups: List<GroupSummary>) {
  val totals =
    remember(groups) {
      groups.groupBy { it.currency }.map { (code, all) ->
        Triple(code, all.sumOf { maxOf(it.myNetMinor, 0) }, all.sumOf { maxOf(-it.myNetMinor, 0) })
      }.filter { it.second != 0L || it.third != 0L }
    }
  val colors = MaterialTheme.money
  Column(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 4.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
    if (totals.isEmpty()) {
      Text("All settled up", style = MaterialTheme.typography.displaySmall)
    }
    totals.forEach { (code, owed, owe) ->
      val net = owed - owe
      Column(Modifier.semantics(mergeDescendants = true) {}) {
        Text(
          if (net > 0) "Overall, you are owed" else if (net < 0) "Overall, you owe" else "Overall, you are even",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
          Money.format(abs(net), code),
          style = if (totals.size == 1) MaterialTheme.typography.displayMedium else MaterialTheme.typography.headlineLarge,
          color = if (net > 0) colors.positive else if (net < 0) colors.negative else colors.settled,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        if (owed > 0 && owe > 0) {
          Text(
            "${Money.format(owed, code)} coming in, ${Money.format(owe, code)} going out",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    }
  }
}

@Composable
private fun GroupRow(group: GroupSummary, onClick: () -> Unit) {
  ListRow(
    onClick = onClick,
    leading = { GroupMark(group.name, group.colorKey) },
    title = group.name,
    subtitle = "${group.members.size} ${if (group.members.size == 1) "person" else "people"} · ${group.expenseCount} ${if (group.expenseCount == 1) "expense" else "expenses"}",
    trailing = { BalanceText(group.myNetMinor, group.currency) },
  )
}
