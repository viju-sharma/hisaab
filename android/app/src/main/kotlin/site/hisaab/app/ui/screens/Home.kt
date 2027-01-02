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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import java.time.LocalTime
import kotlin.math.abs
import site.hisaab.app.R
import site.hisaab.app.core.Money
import site.hisaab.app.data.Endpoints
import site.hisaab.app.data.GroupSummary
import site.hisaab.app.data.HomeData
import site.hisaab.app.data.Person
import site.hisaab.app.ui.LocalUi
import site.hisaab.app.ui.Route
import site.hisaab.app.ui.asState
import site.hisaab.app.ui.components.AppIcon
import site.hisaab.app.ui.components.BalanceText
import site.hisaab.app.ui.components.EmptyState
import site.hisaab.app.ui.components.Eyebrow
import site.hisaab.app.ui.components.GroupMark
import site.hisaab.app.ui.components.ListRow
import site.hisaab.app.ui.components.LitCard
import site.hisaab.app.ui.components.LocalBarInset
import site.hisaab.app.ui.components.Notice
import site.hisaab.app.ui.components.PanelList
import site.hisaab.app.ui.components.PrimaryButton
import site.hisaab.app.ui.components.Refreshable
import site.hisaab.app.ui.components.RollingMoney
import site.hisaab.app.ui.components.ScreenPadding
import site.hisaab.app.ui.components.SecondaryButton
import site.hisaab.app.ui.components.SectionTitle
import site.hisaab.app.ui.components.Skeletons
import site.hisaab.app.ui.components.TopBar
import site.hisaab.app.ui.components.chip
import site.hisaab.app.ui.components.shared
import site.hisaab.app.ui.components.skeleton
import site.hisaab.app.ui.components.toneColor
import site.hisaab.app.ui.load
import site.hisaab.app.ui.theme.Tone
import site.hisaab.app.ui.theme.Type
import site.hisaab.app.ui.theme.hisaab
import site.hisaab.app.ui.theme.money
import site.hisaab.app.ui.theme.toneOf

/** Stands in for the groups until they arrive, so the skeleton has the real screen's shape. */
private val PLACEHOLDER =
  HomeData(
    viewerId = "",
    groups =
      listOf(
        GroupSummary("skeleton-1", "Group name", expenseCount = 12, members = List(5) { Person("$it") }, myNetMinor = 930000),
        GroupSummary("skeleton-2", "Another", expenseCount = 4, members = List(3) { Person("$it") }, myNetMinor = -271900),
        GroupSummary("skeleton-3", "One more group", expenseCount = 7, members = List(2) { Person("$it") }, myNetMinor = 120000),
      ),
  )

private fun greeting(hour: Int) = if (hour < 5) "Good evening" else if (hour < 12) "Good morning" else if (hour < 17) "Good afternoon" else "Good evening"

@Composable
fun HomeScreen() {
  val ui = LocalUi.current
  val home = load(Endpoints.home)
  val waiting = ui.repository.outbox.asState(emptyList())
  val data = home.value
  var showArchived by rememberSaveable { mutableStateOf(false) }
  val hello = remember { greeting(LocalTime.now().hour) }

  Column(Modifier.fillMaxSize()) {
    TopBar(data?.viewerName?.ifBlank { null } ?: "Hisaab", eyebrow = hello) {
      val unread = data?.unreadCount ?: 0
      IconButton({ ui.open(Route.Notifications) }) {
        BadgedBox({ if (unread > 0) Badge(containerColor = MaterialTheme.colorScheme.error, contentColor = MaterialTheme.colorScheme.onError) { Text(if (unread > 99) "99+" else "$unread") } }) {
          AppIcon(R.drawable.ic_bell, if (unread > 0) "Notifications, $unread unread" else "Notifications", size = 24.dp)
        }
      }
    }
    Refreshable(home.pulling, home::pull) {
      LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = ScreenPadding, end = ScreenPadding, top = 8.dp, bottom = ScreenPadding + LocalBarInset.current),
        verticalArrangement = Arrangement.spacedBy(16.dp),
      ) {
        if (data == null && home.error != null) {
          item { EmptyState(R.drawable.ic_cloud_off, "Couldn't load your groups", home.error?.message.orEmpty()) { PrimaryButton("Try again", home::retry) } }
          return@LazyColumn
        }
        // Nothing saved yet: the same layout, drawn as a skeleton, which the real groups fade into.
        val loading = data == null
        val shown = data ?: PLACEHOLDER
        val live = shown.groups.filter { it.archivedAt == null }
        val archived = shown.groups.filter { it.archivedAt != null }

        item(key = "top") {
          Skeletons(loading) {
            Column(
              Modifier.animateContentSize().then(if (loading) Modifier.semantics { contentDescription = "Loading" } else Modifier),
              verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
              Notice(home.staleNotice.takeIf { !loading }, action = "Retry", onAction = home::retry)
              val failed = waiting.count { it.failure != null }
              Notice(
                when {
                  failed > 0 -> "$failed ${if (failed == 1) "entry" else "entries"} couldn't be saved. Open the group to see why."
                  waiting.isNotEmpty() -> "${waiting.size} ${if (waiting.size == 1) "entry is" else "entries are"} waiting for a connection."
                  else -> null
                },
                icon = if (failed > 0) R.drawable.ic_alert else R.drawable.ic_clock,
              )
              if (live.isNotEmpty()) Totals(live, loading)
            }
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
            Skeletons(loading, order = 4) {
              Column {
                SectionTitle("Groups")
                PanelList(live) { GroupRow(it, if (loading) null else ({ ui.open(Route.Group(it.id)) })) }
              }
            }
          }
          if (!loading) {
            item(key = "actions") {
              Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SecondaryButton("New group", { ui.open(Route.GroupForm(null)) }, Modifier.weight(1f), icon = R.drawable.ic_plus)
                SecondaryButton("Join", { ui.open(Route.Join(null)) }, Modifier.weight(1f), icon = R.drawable.ic_link)
              }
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

/**
 * The overall balance, in the lit card. One block per currency: amounts in different currencies
 * are never added together. With one currency its figure is the big one on the screen.
 */
@Composable
internal fun Totals(groups: List<GroupSummary>, loading: Boolean) {
  val totals =
    remember(groups) {
      groups.groupBy { it.currency }.map { (code, all) ->
        Triple(code, all.sumOf { maxOf(it.myNetMinor, 0) }, all.sumOf { maxOf(-it.myNetMinor, 0) })
      }.filter { it.second != 0L || it.third != 0L }
    }
  val colors = MaterialTheme.money
  val tones = totals.map { (_, owed, owe) -> toneOf(owed - owe) }.distinct()
  // Lit by which way the balance leans; grey when it is even, or leans both ways across currencies.
  LitCard(tones.singleOrNull() ?: Tone.Settled, lit = !loading) {
    if (totals.isEmpty()) {
      Eyebrow("Overall, you are even", Tone.Settled)
      Text("All settled up", Modifier.padding(top = 8.dp), style = Type.title)
    }
    totals.forEachIndexed { index, (code, owed, owe) ->
      val net = owed - owe
      val tone = toneOf(net)
      val single = totals.size == 1
      Column(Modifier.fillMaxWidth().padding(top = if (index > 0) 16.dp else 0.dp).semantics(mergeDescendants = true) {}) {
        Eyebrow(if (net > 0) "Overall, you are owed" else if (net < 0) "Overall, you owe" else "Overall, you are even", tone)
        if (single) {
          RollingMoney(Money.format(abs(net), code), Type.display, Modifier.padding(top = 8.dp).skeleton(radius = 16.dp, inset = 0.12f))
        } else {
          Text(Money.format(abs(net), code), Modifier.padding(top = 8.dp).skeleton(), style = Type.title, color = toneColor(tone), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
      }
      if (single) {
        Row(Modifier.padding(top = 24.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          Figure("Owed to you", Money.format(owed, code), colors.positive, Modifier.weight(1f))
          Figure("You owe", Money.format(owe, code), colors.negative, Modifier.weight(1f))
        }
      } else if (owed > 0 && owe > 0) {
        Text("${Money.format(owed, code)} coming in, ${Money.format(owe, code)} going out", Modifier.skeleton(), style = Type.caption, color = MaterialTheme.hisaab.textDim)
      }
    }
  }
}

/** One of the two small panes under the figure in the lit card. */
@Composable
private fun Figure(label: String, amount: String, color: androidx.compose.ui.graphics.Color, modifier: Modifier = Modifier) {
  Column(modifier.chip().padding(horizontal = 16.dp, vertical = 8.dp).semantics(mergeDescendants = true) {}) {
    Text(label, Modifier.skeleton(), style = Type.caption, color = MaterialTheme.hisaab.textDim, maxLines = 1, overflow = TextOverflow.Ellipsis)
    Text(amount, Modifier.skeleton(), style = Type.bodyStrong, color = color, maxLines = 1, overflow = TextOverflow.Ellipsis)
  }
}

@Composable
internal fun GroupRow(group: GroupSummary, onClick: (() -> Unit)?) {
  ListRow(
    onClick = onClick,
    // Both travel into the group's header when the row is opened.
    leading = { GroupMark(group.name, group.colorKey, Modifier.shared("group-mark-${group.id}")) },
    title = group.name,
    titleModifier = Modifier.shared("group-name-${group.id}", resize = true),
    subtitle = "${group.members.size} ${if (group.members.size == 1) "person" else "people"} · ${group.expenseCount} ${if (group.expenseCount == 1) "expense" else "expenses"}",
    trailing = { BalanceText(group.myNetMinor, group.currency) },
  )
}
