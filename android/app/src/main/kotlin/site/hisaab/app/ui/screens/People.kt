package site.hisaab.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import site.hisaab.app.R
import site.hisaab.app.data.Endpoints
import site.hisaab.app.data.PersonBalance
import site.hisaab.app.ui.LocalUi
import site.hisaab.app.ui.Route
import site.hisaab.app.ui.components.Avatar
import site.hisaab.app.ui.components.BalanceText
import site.hisaab.app.ui.components.EmptyState
import site.hisaab.app.ui.components.GroupMark
import site.hisaab.app.ui.components.ListRow
import site.hisaab.app.ui.components.LocalBarInset
import site.hisaab.app.ui.components.LoadingRows
import site.hisaab.app.ui.components.Notice
import site.hisaab.app.ui.components.PanelList
import site.hisaab.app.ui.components.PrimaryButton
import site.hisaab.app.ui.components.Refreshable
import site.hisaab.app.ui.components.ScreenPadding
import site.hisaab.app.ui.components.SectionTitle
import site.hisaab.app.ui.components.TopBar
import site.hisaab.app.ui.load

@Composable
fun PeopleScreen() {
  val people = load(Endpoints.people)
  Column(Modifier.fillMaxSize()) {
    TopBar("People")
    Refreshable(people.pulling, people::pull) {
      LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = ScreenPadding, end = ScreenPadding, top = 8.dp, bottom = ScreenPadding + LocalBarInset.current),
        verticalArrangement = Arrangement.spacedBy(16.dp),
      ) {
        if (people.value != null && people.staleNotice != null) item(key = "notice") { Notice(people.staleNotice, action = "Retry", onAction = people::retry) }
        val all = people.value
        when {
          all == null && people.error == null -> item { LoadingRows() }
          all == null ->
            item { EmptyState(R.drawable.ic_cloud_off, "Couldn't load people", people.error?.message.orEmpty()) { PrimaryButton("Try again", people::retry) } }
          all.isEmpty() ->
            item { EmptyState(R.drawable.ic_users, "Nobody here yet", "People you share a group with appear here, with what is owed across every group.") }
          else -> {
            val (open, settled) = all.partition { it.totals.isNotEmpty() }
            if (open.isNotEmpty()) item(key = "open") { PanelList(open) { PersonRow(it) } }
            if (settled.isNotEmpty()) {
              item(key = "settled") {
                Column {
                  SectionTitle("Settled up")
                  PanelList(settled) { PersonRow(it) }
                }
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun PersonRow(person: PersonBalance) {
  val ui = LocalUi.current
  var expanded by rememberSaveable(person.userId) { mutableStateOf(false) }
  Column {
    ListRow(
      onClick = { if (person.groups.size == 1) ui.open(Route.Group(person.groups[0].groupId, 1)) else expanded = !expanded },
      leading = { Avatar(person.name, person.imageUrl, size = 40.dp) },
      title = person.name,
      subtitle = person.groups.singleOrNull()?.name ?: "${person.groups.size} groups together",
      trailing = {
        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
          if (person.totals.isEmpty()) BalanceText(0, "INR")
          person.totals.forEach { (code, net) -> BalanceText(net, code, positive = "owes you", negative = "you owe") }
        }
      },
    )
    AnimatedVisibility(expanded) {
      Column(Modifier.padding(bottom = 8.dp)) {
        person.groups.forEach { group ->
          Row(
            Modifier.fillMaxWidth()
              .clickable { ui.open(Route.Group(group.groupId, 1)) }
              .heightIn(min = 56.dp)
              .padding(start = 72.dp, end = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            GroupMark(group.name, group.colorKey, size = 24.dp)
            Text(group.name, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            BalanceText(group.netMinor, group.currency, positive = "owes you", negative = "you owe")
          }
        }
      }
    }
  }
}
