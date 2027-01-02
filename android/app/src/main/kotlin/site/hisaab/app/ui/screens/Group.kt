package site.hisaab.app.ui.screens

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import java.io.File
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import site.hisaab.app.R
import site.hisaab.app.core.LedgerFilter
import site.hisaab.app.core.Ledgers
import site.hisaab.app.core.Money
import site.hisaab.app.core.Period
import site.hisaab.app.core.Slice
import site.hisaab.app.core.day
import site.hisaab.app.data.Balances
import site.hisaab.app.data.Endpoints
import site.hisaab.app.data.GroupDetail
import site.hisaab.app.data.ExpenseRow
import site.hisaab.app.data.GroupPage
import site.hisaab.app.data.Ledger
import site.hisaab.app.data.Payment
import site.hisaab.app.data.Pending
import site.hisaab.app.data.Problem
import site.hisaab.app.ui.Loaded
import site.hisaab.app.ui.LocalUi
import site.hisaab.app.ui.Route
import site.hisaab.app.ui.asState
import site.hisaab.app.ui.components.AppIcon
import site.hisaab.app.ui.components.Avatar
import site.hisaab.app.ui.components.BalanceText
import site.hisaab.app.ui.components.Choice
import site.hisaab.app.ui.components.Confirm
import site.hisaab.app.ui.components.EmptyState
import site.hisaab.app.ui.components.Eyebrow
import site.hisaab.app.ui.components.Field
import site.hisaab.app.ui.components.GroupMark
import site.hisaab.app.ui.components.IconTile
import site.hisaab.app.ui.components.LitCard
import site.hisaab.app.ui.components.ListRow
import site.hisaab.app.ui.components.LoadingRows
import site.hisaab.app.ui.components.Notice
import site.hisaab.app.ui.components.Panel
import site.hisaab.app.ui.components.PanelList
import site.hisaab.app.ui.components.PickSheet
import site.hisaab.app.ui.components.PrimaryButton
import site.hisaab.app.ui.components.Refreshable
import site.hisaab.app.ui.components.RollingMoney
import site.hisaab.app.ui.components.ScreenPadding
import site.hisaab.app.ui.components.SecondaryButton
import site.hisaab.app.ui.components.SectionTitle
import site.hisaab.app.ui.components.Segments
import site.hisaab.app.ui.components.Sheet
import site.hisaab.app.ui.components.Skeletons
import site.hisaab.app.ui.components.TopBar
import site.hisaab.app.ui.components.bottomInset
import site.hisaab.app.ui.components.bleed
import site.hisaab.app.ui.components.categoryIcon
import site.hisaab.app.ui.components.layer
import site.hisaab.app.ui.components.layerRow
import site.hisaab.app.ui.components.shared
import site.hisaab.app.ui.components.skeleton
import site.hisaab.app.ui.components.velocityTilt
import site.hisaab.app.ui.load
import site.hisaab.app.ui.pretty
import site.hisaab.app.ui.rememberAction
import site.hisaab.app.ui.theme.Type
import site.hisaab.app.ui.theme.hisaab
import site.hisaab.app.ui.theme.money
import site.hisaab.app.ui.theme.toneOf

private val MONTH = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH)
private val SHORT_MONTH = DateTimeFormatter.ofPattern("MMM", Locale.ENGLISH)

@Composable
fun GroupScreen(id: String, startTab: Int) {
  val ui = LocalUi.current
  val page = load(Endpoints.group(id))
  val ledger = load(Endpoints.ledger(id))
  val waiting = ui.repository.outbox.asState(emptyList()).filter { it.groupId == id && it.kind != Pending.COMMENT }
  var tab by rememberSaveable { mutableStateOf(startTab) }
  val data = page.value
  val list = rememberLazyListState()
  val scope = rememberCoroutineScope()
  val expanded by remember { derivedStateOf { list.firstVisibleItemIndex == 0 } }

  Box(Modifier.fillMaxSize()) {
    Column(Modifier.fillMaxSize()) {
      // The name is in the header below, where it arrives from the row that was tapped.
      TopBar("", onBack = ui::back) {
        if (data != null) IconButton({ ui.open(Route.GroupSettings(id)) }) { AppIcon(R.drawable.ic_settings, "Group settings", size = 24.dp) }
      }
      Refreshable(page.pulling || ledger.pulling, { page.pull(); ledger.pull() }) {
        if (data == null && page.error != null) {
          Column(Modifier.padding(ScreenPadding)) { GroupProblem(page) }
        } else {
          // Nothing saved yet: the same layout as a skeleton, which the group then fades into.
          val loading = data == null
          val shown = data ?: remember(id) { GroupPage(GroupDetail(id, "Group name", viewer = GroupDetail.Viewer("", "MEMBER")), Balances()) }
          var filter by rememberSaveable(stateSaver = FilterSaver) { mutableStateOf(LedgerFilter()) }
          LazyColumn(
            Modifier.fillMaxSize(),
            state = list,
            contentPadding = PaddingValues(start = ScreenPadding, end = ScreenPadding, bottom = 96.dp + bottomInset()),
          ) {
            item(key = "head") {
              Skeletons(loading) {
                Column(
                  Modifier.animateContentSize().padding(bottom = 16.dp).then(if (loading) Modifier.semantics { contentDescription = "Loading" } else Modifier),
                  verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                  Notice((page.staleNotice ?: ledger.staleNotice).takeIf { !loading }, action = "Retry", onAction = { page.retry(); ledger.retry() })
                  Notice(if (shown.group.archivedAt != null) "This group is archived. You can look, but not change anything." else null, icon = R.drawable.ic_archive)
                  Headline(shown, ledger.value?.expenses?.size, loading)
                  Segments(listOf(0 to "Expenses", 1 to "Balances", 2 to "Insights"), tab, { ui.tick(); tab = it })
                }
              }
            }
            if (loading) {
              item(key = "loading") {
                Skeletons(true, order = 4) {
                  PanelList(List(4) { it }) {
                    ListRow(leading = { IconTile(R.drawable.ic_cat_other) }, title = "Expense name", subtitle = "Yesterday · someone paid", trailing = { BalanceText(100000, shown.group.currency, positive = "you lent") })
                  }
                }
              }
            } else {
              when (tab) {
                0 -> expenses(shown, ledger, waiting, filter) { filter = it }
                1 -> item(key = "balances") { BalancesTab(shown, ledger.value) }
                else -> item(key = "insights") {
                  InsightsTab(shown, ledger.value) { category, period ->
                    filter = LedgerFilter(categoryKey = category, period = period)
                    ui.tick()
                    tab = 0
                    scope.launch { list.scrollToItem(0) }
                  }
                }
              }
            }
          }
        }
      }
    }
    AnimatedVisibility(
      data != null && data.group.archivedAt == null && tab == 0,
      Modifier.align(Alignment.BottomEnd).navigationBarsPadding().padding(ScreenPadding),
      enter = scaleIn(),
      exit = scaleOut(),
    ) {
      ExtendedFloatingActionButton(
        text = { Text("Add expense") },
        icon = { AppIcon(R.drawable.ic_plus, "Add expense", size = 24.dp) },
        onClick = { ui.open(Route.ExpenseForm(id, null)) },
        expanded = expanded,
        shape = MaterialTheme.shapes.large,
        containerColor = MaterialTheme.hisaab.text,
        contentColor = MaterialTheme.hisaab.page,
      )
    }
  }
}

@Composable
fun GroupProblem(page: Loaded<GroupPage>) {
  val ui = LocalUi.current
  val error = page.error ?: return
  if (error.problem == Problem.NotFound || error.problem == Problem.Forbidden) {
    EmptyState(R.drawable.ic_users, "You're not in this group", "It may have been deleted, or you may have left it or signed in with another account.") {
      PrimaryButton("Go to your groups", { ui.tab(Route.Home) })
    }
  } else {
    EmptyState(R.drawable.ic_cloud_off, "Couldn't load this group", error.message.orEmpty()) { PrimaryButton("Try again", page::retry) }
  }
}

/** The group's mark and name (both arrive from the row that was tapped), then its balance, lit. */
@Composable
private fun Headline(page: GroupPage, expenseCount: Int?, loading: Boolean) {
  val ui = LocalUi.current
  val group = page.group
  val mine = page.balances.balances.find { it.userId == group.viewer.userId }?.netMinor ?: 0
  val tone = toneOf(mine)
  AskOnce(group.members.size > 1)
  Column(verticalArrangement = Arrangement.spacedBy(24.dp)) {
    Row(Modifier.padding(horizontal = 8.dp), horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
      GroupMark(group.name, group.colorKey, Modifier.shared("group-mark-${group.id}"), size = 56.dp)
      Column(Modifier.weight(1f)) {
        Text(
          group.name,
          Modifier.shared("group-name-${group.id}", resize = true).semantics { heading() }.skeleton(),
          style = Type.title,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
        val people = "${group.members.size} ${if (group.members.size == 1) "person" else "people"}"
        Text(
          if (expenseCount == null) people else "$people · $expenseCount ${if (expenseCount == 1) "expense" else "expenses"}",
          Modifier.skeleton(),
          style = Type.caption,
          color = MaterialTheme.hisaab.textDim,
        )
      }
    }
    LitCard(tone, lit = !loading) {
      Column(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}) {
        Eyebrow(if (mine > 0) "You are owed" else if (mine < 0) "You owe" else "You are settled up", tone)
        RollingMoney(Money.format(abs(mine), group.currency), Type.display, Modifier.padding(top = 8.dp).skeleton(radius = 16.dp, inset = 0.12f))
      }
      if (group.archivedAt == null && !loading) {
        Row(Modifier.padding(top = 24.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          if (group.members.size > 1) SecondaryButton("Settle up", { ui.open(Route.Settle(group.id)) }, Modifier.weight(1f), icon = R.drawable.ic_handshake)
          InviteButton(page, Modifier.weight(1f))
        }
      }
    }
  }
}

fun shareText(context: Context, text: String): Boolean =
  try {
    context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), null))
    true
  } catch (_: ActivityNotFoundException) {
    false
  }

fun inviteText(page: GroupPage, code: String, token: String) =
  "Join ${page.group.name} on Hisaab to split expenses: https://www.hisaab.site/join/$token\nOr enter the code $code"

@Composable
private fun InviteButton(page: GroupPage, modifier: Modifier) {
  val ui = LocalUi.current
  val context = LocalContext.current
  SecondaryButton(
    "Invite",
    {
      val invite = page.group.invite
      if (invite == null) ui.open(Route.GroupSettings(page.group.id)) else shareText(context, inviteText(page, invite.code, invite.token))
    },
    modifier,
    icon = R.drawable.ic_share,
  )
}

// --- Expenses ----------------------------------------------------------------------------------

private val FilterSaver =
  androidx.compose.runtime.saveable.listSaver<LedgerFilter, Any?>(
    save = { listOf(it.text, it.payerId, it.categoryKey, it.onlyMine, it.period.name) },
    restore = { LedgerFilter(it[0] as String, it[1] as String?, it[2] as String?, it[3] as Boolean, Period.valueOf(it[4] as String)) },
  )

private fun LazyListScope.expenses(
  page: GroupPage,
  ledger: Loaded<Ledger>,
  waiting: List<Pending>,
  filter: LedgerFilter,
  onFilter: (LedgerFilter) -> Unit,
) {
  val data = ledger.value
  if (waiting.isNotEmpty()) {
    val arrived = data?.let { all -> all.expenses.mapTo(HashSet()) { it.id } + all.settlements.map { it.id } }.orEmpty()
    val still = waiting.filter { it.id !in arrived }
    if (still.isNotEmpty()) {
      item(key = "waiting") {
        Column(Modifier.animateItem().padding(bottom = 16.dp)) {
          SectionTitle("Not sent yet")
          PanelList(still) { PendingRow(it) }
        }
      }
    }
  }
  if (data == null) {
    item(key = "loading") {
      if (ledger.error == null) LoadingRows()
      else EmptyState(R.drawable.ic_cloud_off, "Couldn't load expenses", ledger.error?.message.orEmpty()) { PrimaryButton("Try again", ledger::retry) }
    }
    return
  }
  if (data.expenses.isEmpty() && data.settlements.isEmpty()) {
    if (waiting.isEmpty()) {
      item(key = "empty") {
        EmptyState(R.drawable.ic_cat_other, "No expenses yet", if (page.group.members.size == 1) "Add the first one, or invite the people you share costs with." else "Add the first one and Hisaab works out the shares.")
      }
    }
    return
  }

  item(key = "filters") { FilterBar(page, data, filter, onFilter) }
  val shown = data.expenses.filter(filter::matches)
  val filtering = filter.count > 0 || filter.text.isNotBlank()
  if (filtering) {
    item(key = "sum") {
      Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("${shown.size} of ${data.expenses.size} expenses", Modifier.weight(1f), style = Type.caption, color = MaterialTheme.hisaab.textDim)
        Text(Money.format(shown.sumOf { it.groupAmountMinor }, page.group.currency), style = Type.bodyStrong)
      }
    }
    if (shown.isEmpty()) {
      item(key = "none") { EmptyState(R.drawable.ic_search, "Nothing matches", "Try fewer filters or a different word.") { SecondaryButton("Clear filters", { onFilter(LedgerFilter()) }) } }
      return
    }
  }
  // Payments are part of the story of a group, but not of a search for an expense.
  val entries: List<Any> =
    if (filtering) shown
    else (data.expenses + data.settlements).sortedByDescending { if (it is ExpenseRow) it.date else (it as Payment).date }

  entries.groupBy { YearMonth.from(if (it is ExpenseRow) it.date.day() else (it as Payment).date.day()) }.forEach { (month, rows) ->
    item(key = "month-$month", contentType = "month") {
      val spent = rows.filterIsInstance<ExpenseRow>().sumOf { it.groupAmountMinor }
      SectionTitle(month.format(MONTH), Modifier.padding(top = 8.dp)) {
        Text(Money.format(spent, page.group.currency), Modifier.padding(end = 8.dp), style = Type.caption, color = MaterialTheme.hisaab.textDim)
      }
    }
    // Separate lazy items, so a group with years of history still opens at once.
    itemsIndexed(rows, key = { _, row -> if (row is ExpenseRow) row.id else (row as Payment).id }, contentType = { _, row -> row::class }) { index, row ->
      // One layer per month, though each row is its own lazy item.
      Column(Modifier.animateItem().layerRow(first = index == 0, last = index == rows.lastIndex)) {
        if (row is ExpenseRow) ExpenseItem(row, page) else PaymentItem(row as Payment, page)
      }
    }
  }
}

@Composable
private fun FilterBar(page: GroupPage, ledger: Ledger, filter: LedgerFilter, onFilter: (LedgerFilter) -> Unit) {
  val ui = LocalUi.current
  var picking by remember { mutableStateOf<String?>(null) }
  val categories = remember(ledger) { ledger.expenses.mapNotNull { it.category }.distinctBy { it.key }.sortedBy { it.label } }
  Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    Field(filter.text, { onFilter(filter.copy(text = it)) }, "Search expenses", maxLength = 60)
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      if (filter.count > 0) Choice("Clear", false, { onFilter(LedgerFilter(text = filter.text)) }, icon = R.drawable.ic_x)
      Choice("Mine", filter.onlyMine, { ui.tick(); onFilter(filter.copy(onlyMine = !filter.onlyMine)) })
      Choice(if (filter.period == Period.Always) "When" else filter.period.label, filter.period != Period.Always, { picking = "period" }, icon = R.drawable.ic_calendar)
      Choice(filter.payerId?.let { id -> "Paid by ${nameOf(id, page)}" } ?: "Paid by", filter.payerId != null, { picking = "payer" }, icon = R.drawable.ic_user)
      if (categories.isNotEmpty()) {
        Choice(categories.find { it.key == filter.categoryKey }?.label ?: "Category", filter.categoryKey != null, { picking = "category" }, icon = R.drawable.ic_filter)
      }
    }
  }
  when (picking) {
    "period" -> PickSheet("When", Period.entries, { it == filter.period }, { picking = null }, { onFilter(filter.copy(period = it)) }, { it.label })
    "payer" ->
      PickSheet("Paid by", page.group.members, { it.userId == filter.payerId }, { picking = null }, { onFilter(filter.copy(payerId = it.userId.takeIf { id -> id != filter.payerId })) }, { nameOf(it.userId, page).sentence() }, leading = { Avatar(it.name, it.imageUrl) })
    "category" ->
      PickSheet("Category", categories, { it.key == filter.categoryKey }, { picking = null }, { onFilter(filter.copy(categoryKey = it.key.takeIf { key -> key != filter.categoryKey })) }, { it.label }, leading = { AppIcon(categoryIcon(it.key), null) })
  }
}

fun nameOf(userId: String, page: GroupPage): String =
  if (userId == page.group.viewer.userId) "you" else page.group.members.find { it.userId == userId }?.name ?: "Former member"

fun String.sentence() = replaceFirstChar { it.uppercase() }

@Composable
private fun ExpenseItem(row: ExpenseRow, page: GroupPage) {
  val ui = LocalUi.current
  val payer = if (row.payers.size == 1) nameOf(row.payers[0].userId, page).let { if (it == "Former member") row.payers[0].name else it }.sentence() else "${row.payers.size} people"
  ListRow(
    onClick = { ui.open(Route.Expense(row.id)) },
    leading = { IconTile(categoryIcon(row.category?.key)) },
    title = row.description,
    // Travels into the expense's own screen.
    titleModifier = Modifier.shared("expense-${row.id}", resize = true),
    subtitle = "${row.date.day().pretty()} · $payer paid ${Money.format(row.amountMinor, row.currency)}" + if (row.commentCount > 0) " · ${row.commentCount} ${if (row.commentCount == 1) "comment" else "comments"}" else "",
    trailing = {
      if (row.involvesMe) BalanceText(row.myImpactMinor, page.group.currency, positive = "you lent", negative = "you borrowed")
      else Text("not involved", style = Type.caption, color = MaterialTheme.money.settled)
    },
  )
}

val METHODS = listOf("UPI" to "UPI", "CASH" to "Cash", "BANK_TRANSFER" to "Bank transfer", "CARD" to "Card", "OTHER" to "Other")

@Composable
private fun PaymentItem(row: Payment, page: GroupPage) {
  var open by remember { mutableStateOf(false) }
  ListRow(
    onClick = { open = true },
    leading = { IconTile(R.drawable.ic_handshake) },
    title = "${payName(row.fromUserId, row.fromName, page).sentence()} paid ${payName(row.toUserId, row.toName, page)}",
    subtitle = "${row.date.day().pretty()} · ${METHODS.toMap()[row.method] ?: "Payment"}",
    trailing = { Text(Money.format(row.amountMinor, row.currency), style = Type.bodyStrong) },
  )
  if (open) PaymentSheet(row, page) { open = false }
}

private fun payName(id: String, fallback: String, page: GroupPage) = nameOf(id, page).let { if (it == "Former member") fallback else it }

@Composable
private fun PaymentSheet(row: Payment, page: GroupPage, onDismiss: () -> Unit) {
  val ui = LocalUi.current
  val deleting = rememberAction()
  var confirm by remember { mutableStateOf(false) }
  // Any member may, as on the web: both people are told.
  val mayDelete = page.group.archivedAt == null
  Sheet("Payment", onDismiss) { close ->
    Column(Modifier.padding(horizontal = 24.dp).padding(bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      Text(Money.format(row.amountMinor, row.currency), style = Type.display)
      Text("${payName(row.fromUserId, row.fromName, page).sentence()} paid ${payName(row.toUserId, row.toName, page)}", style = Type.bodyStrong)
      Text("${row.date.day().pretty()} · ${METHODS.toMap()[row.method] ?: "Payment"}", style = Type.body, color = MaterialTheme.hisaab.textDim)
      if (!row.note.isNullOrBlank()) Text(row.note, style = Type.body)
      if (mayDelete) SecondaryButton("Delete payment", { confirm = true }, Modifier.fillMaxWidth().padding(top = 16.dp), enabled = !deleting.busy, icon = R.drawable.ic_trash, danger = true)
    }
    if (confirm) {
      Confirm("Delete this payment?", "Both balances go back to what they were before it. The other person is told.", "Delete", {
        deleting.run(onDone = { close(); ui.say("Payment deleted.") }) { ui.repository.deletePayment(row.id, page.group.id) }
      }, { confirm = false })
    }
  }
}

@Composable
private fun PendingRow(entry: Pending) {
  val ui = LocalUi.current
  val scope = rememberCoroutineScope()
  var confirm by remember { mutableStateOf(false) }
  Column {
    ListRow(
      leading = { IconTile(if (entry.failure == null) R.drawable.ic_clock else R.drawable.ic_alert) },
      title = entry.title,
      subtitle = entry.failure ?: "Will be sent when you're online",
      subtitleColor = if (entry.failure == null) MaterialTheme.hisaab.textDim else MaterialTheme.colorScheme.error,
      trailing = { Text(Money.format(entry.amountMinor, entry.currency), style = Type.bodyStrong) },
    )
    Row(Modifier.padding(start = 56.dp, bottom = 8.dp)) {
      TextButton({ scope.launch { ui.repository.retry(entry.id) } }) { Text("Send now") }
      TextButton({ confirm = true }) { Text("Discard", color = MaterialTheme.colorScheme.error) }
    }
  }
  if (confirm) Confirm("Discard this entry?", "It hasn't reached your group, so nobody else will see it.", "Discard", { ui.container.scope.launch { ui.repository.discard(entry.id) } }, { confirm = false })
}

// --- Balances ----------------------------------------------------------------------------------

@Composable
private fun BalancesTab(page: GroupPage, ledger: Ledger?) {
  val group = page.group
  var simplified by rememberSaveable(group.simplifyDebts) { mutableStateOf(group.simplifyDebts) }
  val transfers = if (simplified) page.balances.simplified else page.balances.pairwise
  val nothingToSimplify = page.balances.simplified.toSet() == page.balances.pairwise.toSet()
  Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    if (transfers.isEmpty()) {
      EmptyState(R.drawable.ic_check, "All settled up", "Nobody in this group owes anything.")
    } else {
      SectionTitle(if (simplified && !nothingToSimplify) "Fewest payments to settle" else "Who owes whom") {
        if (!nothingToSimplify) TextButton({ simplified = !simplified }) { Text(if (simplified) "Show each debt" else "Simplify") }
      }
      PanelList(transfers) { TransferRow(it, page) }
    }
    SectionTitle("Everyone")
    // A sideways row of cards that lean with the flick. It runs to the edges of the screen.
    val row = rememberLazyListState()
    LazyRow(Modifier.bleed(ScreenPadding), state = row, contentPadding = PaddingValues(horizontal = ScreenPadding), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      items(page.balances.balances.sortedByDescending { it.netMinor }, key = { it.userId }) { net ->
        val colors = MaterialTheme.money
        Column(Modifier.velocityTilt(row).width(144.dp).layer().padding(16.dp).semantics(mergeDescendants = true) {}) {
          Avatar(net.name, net.imageUrl)
          Text(payName(net.userId, net.name, page).sentence(), Modifier.padding(top = 8.dp), style = Type.bodyStrong, maxLines = 1, overflow = TextOverflow.Ellipsis)
          Text(
            if (net.netMinor == 0L) "settled" else "${if (net.netMinor > 0) "gets back" else "owes"} ${Money.format(abs(net.netMinor), group.currency)}",
            style = Type.captionStrong,
            color = if (net.netMinor > 0) colors.positive else if (net.netMinor < 0) colors.negative else colors.settled,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
    }
    val payments = ledger?.settlements.orEmpty()
    if (payments.isNotEmpty()) {
      SectionTitle("Payments")
      PanelList(payments.take(20)) { PaymentItem(it, page) }
    }
  }
}

@Composable
private fun TransferRow(transfer: Balances.Transfer, page: GroupPage) {
  val ui = LocalUi.current
  val reminding = rememberAction()
  val viewer = page.group.viewer.userId
  val archived = page.group.archivedAt != null
  val mine = transfer.fromUserId == viewer || transfer.toUserId == viewer
  Column {
    ListRow(
      leading = { Avatar(transfer.fromName, transfer.fromImageUrl) },
      title = payName(transfer.fromUserId, transfer.fromName, page).sentence(),
      // On its own line, so a long name can never hide who is owed.
      subtitle = "${if (transfer.fromUserId == viewer) "owe" else "owes"} ${payName(transfer.toUserId, transfer.toName, page)}",
      trailing = {
        Text(
          Money.format(transfer.amountMinor, page.group.currency),
          style = Type.bodyStrong,
          color = if (transfer.fromUserId == viewer) MaterialTheme.money.negative else if (transfer.toUserId == viewer) MaterialTheme.money.positive else MaterialTheme.colorScheme.onSurface,
        )
      },
    )
    if (!archived && mine) {
      Row(Modifier.padding(start = 56.dp, bottom = 8.dp)) {
        TextButton({ ui.open(Route.Settle(page.group.id, transfer.fromUserId, transfer.toUserId, transfer.amountMinor)) }) {
          Text(if (transfer.fromUserId == viewer) "Record payment" else "They paid me")
        }
        if (transfer.toUserId == viewer) {
          TextButton({ reminding.run(onDone = { ui.say("Reminder sent to ${transfer.fromName}.") }) { ui.repository.remind(page.group.id, transfer.fromUserId) } }, enabled = !reminding.busy) { Text("Remind") }
        }
      }
    }
  }
}

@Composable
private fun Bar(fraction: Float, color: androidx.compose.ui.graphics.Color, modifier: Modifier = Modifier) {
  val width by androidx.compose.animation.core.animateFloatAsState(fraction.coerceIn(0f, 1f), androidx.compose.animation.core.tween(500, easing = site.hisaab.app.ui.theme.Settle), label = "bar")
  Box(modifier.fillMaxWidth().height(4.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant)) {
    Box(Modifier.fillMaxWidth(width).fillMaxHeight().background(color))
  }
}

// --- Insights ----------------------------------------------------------------------------------

@Composable
private fun InsightsTab(page: GroupPage, ledger: Ledger?, onCategory: (String?, Period) -> Unit) {
  val ui = LocalUi.current
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  if (ledger == null) return LoadingRows(4)
  if (ledger.expenses.isEmpty()) return EmptyState(R.drawable.ic_chart, "Nothing to show yet", "Add a few expenses to see where the money goes.")

  val currency = page.group.currency
  val names = remember(page) { page.group.members.associate { it.userId to it.name } }
  var period by rememberSaveable { mutableStateOf(Period.Always) }
  val insights = remember(ledger, names, period) { Ledgers.insights(ledger, page.group.viewer.userId, names, LocalDate.now(), period) }
  Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      Period.entries.forEach { Choice(it.label, it == period, { ui.tick(); period = it }) }
    }
    Panel {
      Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Column {
          Text("Group spending", style = Type.caption, color = MaterialTheme.hisaab.textDim)
          // Title size: the big figure on this screen is the balance in the lit card above.
          Text(Money.format(insights.totalMinor, currency), style = Type.title)
        }
        Row {
          Figure("Your share", insights.myShareMinor, currency, Modifier.weight(1f))
          Figure("You paid", insights.myPaidMinor, currency, Modifier.weight(1f))
        }
      }
    }
    if (insights.totalMinor > 0) {
      SectionTitle("Where it went")
      Panel { Donut(Ledgers.ring(insights.byCategory), insights.totalMinor, currency) }
      PanelList(insights.byCategory) { slice -> CategoryRow(slice, currency) { onCategory(slice.key, period) } }
      SectionTitle("Each person's share")
    }
    PanelList(insights.byPerson) { slice -> SliceRow(slice, currency) { Avatar(slice.label, page.group.members.find { it.userId == slice.key }?.imageUrl, size = 24.dp) } }
    SectionTitle("Last six months")
    Months(insights.byMonth, currency)
    SecondaryButton(
      "Export as spreadsheet",
      {
        scope.launch {
          val shared =
            try {
              val file =
                withContext(Dispatchers.IO) {
                  val folder = File(context.cacheDir, "exports").apply { deleteRecursively(); mkdirs() }
                  val name = page.group.name.replace(Regex("[^\\p{L}\\p{N} _-]"), "").trim().ifEmpty { "Group" }
                  File(folder, "$name - Hisaab.csv").apply { writeText(Ledgers.csv(ledger, currency, names)) }
                }
              val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
              context.startActivity(
                Intent.createChooser(
                  Intent(Intent.ACTION_SEND).setType("text/csv").putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION).apply { clipData = android.content.ClipData.newRawUri(null, uri) },
                  null,
                )
              )
              true
            } catch (_: java.io.IOException) {
              false
            }
          if (!shared) ui.say("Couldn't make the file. Free up some space and try again.")
        }
      },
      Modifier.fillMaxWidth(),
      icon = R.drawable.ic_download,
    )
  }
}

/** The split at a glance. The rows under it carry the names and exact figures. */
@Composable
private fun Donut(slices: List<Slice>, total: Long, currency: String) {
  val colors = MaterialTheme.money
  val drawn = remember { androidx.compose.animation.core.Animatable(0f) }
  LaunchedEffect(Unit) { drawn.animateTo(1f, androidx.compose.animation.core.tween(600, easing = site.hisaab.app.ui.theme.Settle)) }
  val summary = "Spending by category: " + slices.joinToString { "${it.label} ${percent(it.fraction)}" }
  Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
    androidx.compose.foundation.Canvas(Modifier.size(176.dp).semantics { contentDescription = summary }) {
      val width = 24.dp.toPx()
      val gap = if (slices.size > 1) 2.dp.toPx() / (size.minDimension - width) * 114.6f else 0f
      var start = -90f
      slices.forEach { slice ->
        val sweep = slice.fraction * 360f * drawn.value
        drawArc(
          slice.color?.let { colors.chart[it] } ?: colors.chartOther,
          start,
          (sweep - gap).coerceAtLeast(0.8f),
          useCenter = false,
          topLeft = androidx.compose.ui.geometry.Offset(width / 2, width / 2),
          size = androidx.compose.ui.geometry.Size(size.width - width, size.height - width),
          style = androidx.compose.ui.graphics.drawscope.Stroke(width),
        )
        start += sweep
      }
    }
    Column(Modifier.width(112.dp), horizontalAlignment = Alignment.CenterHorizontally) {
      Text("Total", style = Type.caption, color = MaterialTheme.hisaab.textDim)
      Text(Money.format(total, currency), style = Type.bodyStrong, textAlign = androidx.compose.ui.text.style.TextAlign.Center, maxLines = 2)
    }
  }
}

private fun percent(fraction: Float): String = if (fraction > 0 && fraction < 0.01f) "<1%" else "${"%.0f".format(fraction * 100)}%"

@Composable
private fun CategoryRow(slice: Slice, currency: String, onClick: () -> Unit) {
  val colors = MaterialTheme.money
  Row(
    Modifier.fillMaxWidth().then(if (slice.key != null) Modifier.clickable(onClickLabel = "See these expenses", onClick = onClick) else Modifier).heightIn(min = 48.dp).padding(horizontal = 16.dp, vertical = 8.dp).semantics(mergeDescendants = true) {},
    horizontalArrangement = Arrangement.spacedBy(16.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Box(Modifier.size(16.dp).clip(CircleShape).background(slice.color?.let { colors.chart[it] } ?: colors.chartOther))
    Text(slice.label, Modifier.weight(1f), style = Type.bodyStrong, maxLines = 1, overflow = TextOverflow.Ellipsis)
    Text(Money.format(slice.amountMinor, currency), style = Type.bodyStrong)
    Text(percent(slice.fraction), Modifier.widthIn(min = 32.dp), style = Type.caption, color = MaterialTheme.hisaab.textDim, textAlign = androidx.compose.ui.text.style.TextAlign.End)
  }
}

@Composable
private fun Figure(label: String, minor: Long, currency: String, modifier: Modifier) {
  Column(modifier.semantics(mergeDescendants = true) {}) {
    Text(label, style = Type.caption, color = MaterialTheme.hisaab.textDim)
    Text(Money.format(minor, currency), style = Type.bodyStrong)
  }
}

@Composable
private fun SliceRow(slice: Slice, currency: String, icon: @Composable () -> Unit) {
  Row(Modifier.fillMaxWidth().padding(16.dp).semantics(mergeDescendants = true) {}, horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
    Box(Modifier.size(24.dp), contentAlignment = Alignment.Center) { icon() }
    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(slice.label, Modifier.weight(1f), style = Type.bodyStrong, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text("${Money.format(slice.amountMinor, currency)}  ${"%.0f".format(slice.fraction * 100)}%", style = Type.caption, color = MaterialTheme.hisaab.textDim)
      }
      Bar(slice.fraction, MaterialTheme.hisaab.text)
    }
  }
}

@Composable
private fun Months(months: List<Pair<YearMonth, Long>>, currency: String) {
  val largest = months.maxOf { it.second }.coerceAtLeast(1)
  Panel {
    Row(Modifier.fillMaxWidth().height(168.dp).padding(16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      months.forEach { (month, total) ->
        Column(
          Modifier.weight(1f).fillMaxHeight().semantics(mergeDescendants = true) { contentDescription = "${month.format(MONTH)}, ${Money.format(total, currency)}" },
          verticalArrangement = Arrangement.spacedBy(8.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
        ) {
          Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
            val height by androidx.compose.animation.core.animateFloatAsState((total.toFloat() / largest).coerceAtLeast(0.02f), androidx.compose.animation.core.tween(500, easing = site.hisaab.app.ui.theme.Settle), label = "month")
            Box(
              Modifier.fillMaxWidth().fillMaxHeight(height).clip(MaterialTheme.shapes.small)
                .background(if (month == months.last().first) MaterialTheme.hisaab.text else MaterialTheme.hisaab.textDim.copy(alpha = 0.3f))
            )
          }
          Text(month.format(SHORT_MONTH), style = Type.captionStrong, color = MaterialTheme.hisaab.textDim, maxLines = 1)
        }
      }
    }
    Text(
      "Highest month: ${Money.format(largest, currency)}",
      Modifier.padding(start = 16.dp, bottom = 16.dp),
      style = Type.caption,
      color = MaterialTheme.hisaab.textDim,
    )
  }
}
