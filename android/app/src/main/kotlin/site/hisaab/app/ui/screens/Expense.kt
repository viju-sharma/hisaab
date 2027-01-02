package site.hisaab.app.ui.screens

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import site.hisaab.app.R
import site.hisaab.app.core.Ids
import site.hisaab.app.core.Money
import site.hisaab.app.core.day
import site.hisaab.app.data.ApiException
import site.hisaab.app.data.CommentInput
import site.hisaab.app.data.Endpoints
import site.hisaab.app.data.ExpenseDetail
import site.hisaab.app.data.Outcome
import site.hisaab.app.data.Pending
import site.hisaab.app.data.Problem
import site.hisaab.app.ui.LocalUi
import site.hisaab.app.ui.Route
import site.hisaab.app.ui.ago
import site.hisaab.app.ui.asState
import site.hisaab.app.ui.components.AppIcon
import site.hisaab.app.ui.components.Avatar
import site.hisaab.app.ui.components.HoldConfirm
import site.hisaab.app.ui.components.IconTile
import site.hisaab.app.ui.components.RollingMoney
import site.hisaab.app.ui.components.EmptyState
import site.hisaab.app.ui.components.Field
import site.hisaab.app.ui.components.ListRow
import site.hisaab.app.ui.components.LoadingRows
import site.hisaab.app.ui.components.Notice
import site.hisaab.app.ui.components.PanelList
import site.hisaab.app.ui.components.PrimaryButton
import site.hisaab.app.ui.components.Refreshable
import site.hisaab.app.ui.components.ScreenPadding
import site.hisaab.app.ui.components.SectionTitle
import site.hisaab.app.ui.components.TopBar
import site.hisaab.app.ui.components.categoryIcon
import site.hisaab.app.ui.components.shared
import site.hisaab.app.ui.load
import site.hisaab.app.ui.theme.hisaab
import site.hisaab.app.ui.theme.Type
import site.hisaab.app.ui.pretty
import site.hisaab.app.ui.rememberAction

@Composable
fun ExpenseScreen(id: String) {
  val ui = LocalUi.current
  val expense = load(Endpoints.expense(id))
  val detail = expense.value
  val deleting = rememberAction()
  var confirm by remember { mutableStateOf(false) }
  val waiting = ui.repository.outbox.asState(emptyList()).filter { it.kind == Pending.COMMENT && it.parentId == id }
  // Known only once the group has been read; until then the server decides.
  val archived = detail?.let { ui.repository.peek(Endpoints.group(it.groupId)) }?.group?.archivedAt != null

  Column(Modifier.fillMaxSize().navigationBarsPadding().imePadding()) {
    TopBar("Expense", onBack = ui::back) {
      if (detail != null && !archived) {
        IconButton({ ui.open(Route.ExpenseForm(detail.groupId, id)) }) { AppIcon(R.drawable.ic_pencil, "Edit expense") }
        IconButton({ confirm = true }, enabled = !deleting.busy) { AppIcon(R.drawable.ic_trash, "Delete expense") }
      }
    }
    Refreshable(expense.pulling, expense::pull, Modifier.weight(1f)) {
      if (detail == null) {
        Column(Modifier.padding(ScreenPadding)) {
          val error = expense.error
          when {
            error == null -> LoadingRows(4)
            error.problem == Problem.NotFound || error.problem == Problem.Forbidden ->
              EmptyState(R.drawable.ic_trash, "This expense isn't here any more", "It was deleted, or you are no longer in its group.") { PrimaryButton("Go back", ui::back) }
            else -> EmptyState(R.drawable.ic_cloud_off, "Couldn't load this expense", error.message.orEmpty()) { PrimaryButton("Try again", expense::retry) }
          }
        }
      } else {
        Details(detail, expense.staleNotice, waiting, expense::retry)
      }
    }
    if (detail != null && !archived) CommentBar(detail)
  }

  if (confirm && detail != null) {
    HoldConfirm("Delete ${detail.description}?", "Everyone's balance is worked out again without it. You can undo this straight afterwards.", "Hold to delete", {
      deleting.run(
        onDone = {
          ui.back()
          ui.say("Expense deleted.", "Undo") {
            ui.container.scope.launch {
              try {
                ui.repository.restoreExpense(id, detail.groupId)
                ui.say("Expense restored.")
              } catch (error: ApiException) {
                ui.say(error.message.orEmpty())
              }
            }
          }
        }
      ) { ui.repository.deleteExpense(id, detail.groupId) }
    }, { confirm = false })
  }
}

private fun nameIn(detail: ExpenseDetail, line: ExpenseDetail.Line) = if (line.userId == detail.viewerId) "You" else line.user.name ?: "Someone"

private val SPLIT_NAMES = mapOf("EQUAL" to "Split equally", "EXACT" to "Split by amount", "PERCENT" to "Split by percent", "SHARES" to "Split by shares", "ITEMISED" to "Split by item")

@Composable
private fun Details(detail: ExpenseDetail, notice: String?, waiting: List<Pending>, onRetry: () -> Unit) {
  val list = rememberLazyListState()
  val count = (detail.comments.map { it.id } + waiting.map { it.id }).distinct().size
  var seen by remember { mutableStateOf(count) }
  LaunchedEffect(count) {
    if (count > seen) list.animateScrollToItem(list.layoutInfo.totalItemsCount)
    seen = count
  }
  LazyColumn(
    Modifier.fillMaxSize(),
    state = list,
    contentPadding = PaddingValues(start = ScreenPadding, end = ScreenPadding, bottom = 24.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    item(key = "head") {
      Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Notice(notice, action = "Retry", onAction = onRetry)
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
          IconTile(categoryIcon(detail.category?.key))
          Column(Modifier.weight(1f)) {
            // Arrives from the row that was tapped.
            Text(detail.description, Modifier.shared("expense-${detail.id}", resize = true), style = Type.title)
            Text(
              listOfNotNull(detail.group.name, detail.date.day().pretty(), detail.category?.label).joinToString(" · "),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
        Column {
          RollingMoney(Money.format(detail.amountMinor, detail.currency), Type.display)
          if (detail.currency != detail.group.currency) {
            Text(
              "${Money.format(detail.groupAmountMinor, detail.group.currency)} at ${Money.rate(detail.exchangeRate)} ${detail.group.currency} per ${detail.currency}",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
        if (!detail.notes.isNullOrBlank()) SelectionContainer { Text(detail.notes, style = MaterialTheme.typography.bodyLarge) }
      }
    }
    item(key = "paid") {
      Column {
        SectionTitle("Paid by")
        PanelList(detail.payers) { LineRow(detail, it) }
      }
    }
    item(key = "split") {
      Column {
        SectionTitle(SPLIT_NAMES[detail.splitMethod] ?: "Split")
        PanelList(detail.splits) { LineRow(detail, it) }
        Text(
          "Added by ${if (detail.createdBy.id == detail.viewerId) "you" else detail.createdBy.name ?: "someone"} ${detail.createdAt.ago().replaceFirstChar { it.lowercase() }}",
          Modifier.padding(top = 8.dp),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
    val arrived = detail.comments.mapTo(HashSet()) { it.id }
    val unsent = waiting.filter { it.id !in arrived }
    if (detail.comments.isNotEmpty() || unsent.isNotEmpty()) item(key = "comments") { SectionTitle("Comments") }
    items(detail.comments, key = { it.id }) { comment ->
      CommentRow(if (comment.user.id == detail.viewerId) "You" else comment.user.name ?: "Someone", comment.user.imageUrl, comment.body, comment.createdAt.ago(), Modifier.animateItem())
    }
    items(unsent, key = { it.id }) { UnsentComment(it, Modifier.animateItem()) }
  }
}

@Composable
private fun LineRow(detail: ExpenseDetail, line: ExpenseDetail.Line) {
  ListRow(
    leading = { Avatar(line.user.name, line.user.imageUrl) },
    title = nameIn(detail, line),
    subtitle =
      when {
        detail.splitMethod == "SHARES" && line.weight != null -> "${line.weight} ${if (line.weight == 1) "share" else "shares"}"
        detail.splitMethod == "PERCENT" && line.percentBp != null -> "${Money.toInput(line.percentBp.toLong(), "INR").ifEmpty { "0" }}%"
        else -> null
      },
    trailing = { Text(Money.format(line.amountMinor, detail.currency), style = MaterialTheme.typography.titleMedium) },
  )
}

@Composable
private fun CommentRow(name: String, imageUrl: String?, body: String, note: String, modifier: Modifier = Modifier, failed: Boolean = false, actions: @Composable () -> Unit = {}) {
  Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
    Avatar(name, imageUrl, size = 32.dp)
    Column(Modifier.weight(1f)) {
      Text("$name · $note", style = MaterialTheme.typography.bodySmall, color = if (failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
      SelectionContainer { Text(body, style = MaterialTheme.typography.bodyLarge) }
      actions()
    }
  }
}

@Composable
private fun UnsentComment(entry: Pending, modifier: Modifier) {
  val ui = LocalUi.current
  val scope = ui.container.scope
  CommentRow("You", null, entry.title, entry.failure ?: "waiting for a connection", modifier, failed = entry.failure != null) {
    if (entry.failure != null) {
      Row {
        TextButton({ scope.launch { ui.repository.retry(entry.id) } }) { Text("Send again") }
        TextButton({ scope.launch { ui.repository.discard(entry.id) } }) { Text("Discard") }
      }
    }
  }
}

@Composable
private fun CommentBar(detail: ExpenseDetail) {
  val ui = LocalUi.current
  val sending = rememberAction()
  var text by rememberSaveable { mutableStateOf("") }
  fun send() {
    val body = text.trim()
    if (body.isEmpty() || sending.busy) return
    text = ""
    sending.run(
      onError = { error ->
        // Hand the words back rather than lose them.
        text = body
        ui.say(error.message.orEmpty())
        true
      }
    ) {
      val outcome = ui.repository.addComment(detail.groupId, detail.id, CommentInput(Ids.new(), body))
      if (outcome is Outcome.Refused) throw ApiException(Problem.Rejected, outcome.message)
    }
  }
  HorizontalDivider(color = MaterialTheme.hisaab.hairline)
  Row(Modifier.fillMaxWidth().padding(start = ScreenPadding, end = 8.dp, top = 4.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
    Field(text, { text = it }, "Add a comment", Modifier.weight(1f), maxLength = 1000, imeAction = ImeAction.Send, onDone = ::send)
    IconButton(::send, Modifier.padding(start = 4.dp), enabled = text.isNotBlank() && !sending.busy) { AppIcon(R.drawable.ic_send, "Send comment", size = 24.dp) }
  }
}
