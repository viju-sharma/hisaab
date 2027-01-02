package site.hisaab.app.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import site.hisaab.app.R
import site.hisaab.app.core.Ids
import site.hisaab.app.core.MAX_AMOUNT_MINOR
import site.hisaab.app.core.Money
import site.hisaab.app.core.SplitInput
import site.hisaab.app.core.currencyOf
import site.hisaab.app.core.day
import site.hisaab.app.data.Endpoints
import site.hisaab.app.data.GroupPage
import site.hisaab.app.data.PayerInput
import site.hisaab.app.data.RecurringInput
import site.hisaab.app.data.RecurringItem
import site.hisaab.app.ui.LocalUi
import site.hisaab.app.ui.Route
import site.hisaab.app.ui.components.AmountField
import site.hisaab.app.ui.components.AppIcon
import site.hisaab.app.ui.components.Avatar
import site.hisaab.app.ui.components.Choice
import site.hisaab.app.ui.components.Confirm
import site.hisaab.app.ui.components.DateDialog
import site.hisaab.app.ui.components.EmptyState
import site.hisaab.app.ui.components.Field
import site.hisaab.app.ui.components.IconTile
import site.hisaab.app.ui.components.ListRow
import site.hisaab.app.ui.components.LoadingRows
import site.hisaab.app.ui.components.Notice
import site.hisaab.app.ui.components.PanelList
import site.hisaab.app.ui.components.PickSheet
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
fun RecurringScreen(groupId: String) {
  val ui = LocalUi.current
  val rows = load(Endpoints.recurring(groupId))
  val group = load(Endpoints.group(groupId)).value?.group
  val writable = group != null && group.archivedAt == null
  val items = rows.value
  Column(Modifier.fillMaxSize()) {
    TopBar("Repeating expenses", onBack = ui::back) {
      if (writable) IconButton({ ui.open(Route.RecurringForm(groupId)) }) { AppIcon(R.drawable.ic_plus, "Add repeating expense", size = 24.dp) }
    }
    Refreshable(rows.pulling, rows::pull) {
      LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = ScreenPadding, end = ScreenPadding, bottom = 24.dp + bottomInset()), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        if (items != null && rows.staleNotice != null) item(key = "notice") { Notice(rows.staleNotice, action = "Retry", onAction = rows::retry) }
        item(key = "rows") {
          when {
            items == null && rows.error == null -> LoadingRows(3)
            items == null -> EmptyState(R.drawable.ic_cloud_off, "Couldn't load these", rows.error?.message.orEmpty()) { PrimaryButton("Try again", rows::retry) }
            items.isEmpty() ->
              EmptyState(R.drawable.ic_refresh, "Nothing repeats yet", "Rent, internet, a shared subscription. Set it once and Hisaab adds it each time.") {
                if (writable) PrimaryButton("Add one", { ui.open(Route.RecurringForm(groupId)) })
              }
            else -> PanelList(items) { RecurringRow(it, groupId, writable) }
          }
        }
      }
    }
  }
}

@Composable
private fun RecurringRow(item: RecurringItem, groupId: String, writable: Boolean) {
  val ui = LocalUi.current
  val changing = rememberAction()
  var confirm by remember { mutableStateOf(false) }
  ListRow(
    leading = { IconTile(if (item.isPaused) R.drawable.ic_pause else R.drawable.ic_refresh) },
    title = item.description,
    subtitle = "${Money.format(item.amountMinor, item.currency)} · ${item.schedule.replaceFirstChar { it.lowercase() }} · ${if (item.isPaused) "paused" else "next ${item.nextRunAt.day().pretty()}"}",
    trailing = {
      if (writable) {
        Row {
          IconButton({ changing.run { ui.repository.setRecurringPaused(item.id, groupId, !item.isPaused) } }, enabled = !changing.busy) {
            AppIcon(if (item.isPaused) R.drawable.ic_play else R.drawable.ic_pause, if (item.isPaused) "Resume ${item.description}" else "Pause ${item.description}")
          }
          IconButton({ confirm = true }, enabled = !changing.busy) { AppIcon(R.drawable.ic_trash, "Delete ${item.description}") }
        }
      }
    },
  )
  if (confirm) {
    Confirm("Stop ${item.description}?", "It won't be added again. Expenses it already added stay.", "Stop", { changing.run { ui.repository.deleteRecurring(item.id, groupId) } }, { confirm = false })
  }
}

private val FREQUENCIES = listOf("WEEKLY" to "Weekly", "FORTNIGHTLY" to "Every 2 weeks", "MONTHLY" to "Monthly", "QUARTERLY" to "Every 3 months", "YEARLY" to "Yearly", "DAILY" to "Daily")

@Composable
fun RecurringFormScreen(groupId: String) {
  val ui = LocalUi.current
  val page = load(Endpoints.group(groupId))
  Column(Modifier.fillMaxSize().navigationBarsPadding().imePadding()) {
    TopBar("Repeating expense", onBack = ui::back)
    val data = page.value
    if (data == null) Column(Modifier.padding(ScreenPadding)) { if (page.error == null) LoadingRows(3) else GroupProblem(page) } else Form(data)
  }
}

@Composable
private fun androidx.compose.foundation.layout.ColumnScope.Form(page: GroupPage) {
  val ui = LocalUi.current
  val group = page.group
  val id = rememberSaveable { Ids.new() }
  var description by rememberSaveable { mutableStateOf("") }
  var amount by rememberSaveable { mutableStateOf("") }
  var payer by rememberSaveable { mutableStateOf(group.viewer.userId) }
  var people by rememberSaveable { mutableStateOf(group.members.map { it.userId }) }
  var frequency by rememberSaveable { mutableStateOf("MONTHLY") }
  var start by rememberSaveable { mutableStateOf(LocalDate.now().toString()) }
  var tried by rememberSaveable { mutableStateOf(false) }
  var refusal by rememberSaveable { mutableStateOf<String?>(null) }
  var picking by remember { mutableStateOf<String?>(null) }
  val saving = rememberAction()
  val focus = remember { FocusRequester() }
  LaunchedEffect(Unit) { if (amount.isEmpty()) focus.requestFocus() }
  val minor = Money.parse(amount, group.currency) ?: 0
  val problem =
    when {
      minor <= 0 -> "Enter an amount greater than zero."
      minor > MAX_AMOUNT_MINOR -> "That amount is too large."
      description.isBlank() -> "What is it for?"
      people.isEmpty() -> "Pick at least one person."
      else -> null
    }
  fun save() {
    tried = true
    if (problem != null) return ui.rejectFeel()
    val first = LocalDate.parse(start)
    saving.run(onError = { refusal = it.message; true }, onDone = { ui.back(); ui.say("Saved. It starts ${first.pretty().replaceFirstChar { it.lowercase() }}.") }) {
      ui.repository.addRecurring(
        RecurringInput(
          id = id,
          groupId = group.id,
          description = description.trim(),
          currency = group.currency,
          amountMinor = minor,
          payers = listOf(PayerInput(payer, minor)),
          split = SplitInput.Equal(people),
          frequency = frequency,
          anchorDay = first.dayOfMonth.takeIf { frequency == "MONTHLY" || frequency == "QUARTERLY" || frequency == "YEARLY" },
          weekday = (first.dayOfWeek.value % 7).takeIf { frequency == "WEEKLY" || frequency == "FORTNIGHTLY" },
          startDate = start,
        )
      )
    }
  }
  Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = ScreenPadding).padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
    Row(Modifier.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      Text(currencyOf(group.currency).symbol.trim('\u00A0'), style = MaterialTheme.typography.displaySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
      AmountField(amount, { amount = it; refusal = null }, "Amount", Modifier.weight(1f).focusRequester(focus), MaterialTheme.typography.displayMedium, TextAlign.Start)
    }
    Field(description, { description = it; refusal = null }, "What is it for?")
    SectionTitle("How often")
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      FREQUENCIES.forEach { (key, label) -> Choice(label, key == frequency, { ui.tick(); frequency = key }) }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      Choice("From ${LocalDate.parse(start).pretty().replaceFirstChar { it.lowercase() }}", false, { picking = "date" }, Modifier.weight(1f), icon = R.drawable.ic_calendar)
      Choice("${nameOf(payer, page).sentence()} ${if (payer == group.viewer.userId) "pay" else "pays"}", false, { picking = "payer" }, Modifier.weight(1f), icon = R.drawable.ic_user)
    }
    SectionTitle("Split equally between")
    PanelList(group.members) { member ->
      val on = member.userId in people
      ListRow(
        onClick = { people = if (on) people - member.userId else people + member.userId },
        leading = { Avatar(member.name, member.imageUrl) },
        title = nameOf(member.userId, page).sentence(),
        trailing = { if (on) AppIcon(R.drawable.ic_check, "Included") },
      )
    }
  }
  HorizontalDivider(color = MaterialTheme.hisaab.hairline)
  Column(Modifier.fillMaxWidth().padding(horizontal = ScreenPadding, vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
    val message = refusal ?: problem.takeIf { tried }
    if (message != null) Text(message, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
    PrimaryButton("Save", ::save, Modifier.fillMaxWidth(), busy = saving.busy)
  }
  when (picking) {
    "date" -> DateDialog(LocalDate.parse(start), { start = it.toString() }, { picking = null })
    "payer" -> PickSheet("Who pays?", group.members, { it.userId == payer }, { picking = null }, { payer = it.userId }, { nameOf(it.userId, page).sentence() }, leading = { Avatar(it.name, it.imageUrl) })
  }
}
