package site.hisaab.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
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
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import site.hisaab.app.R
import site.hisaab.app.core.ExpenseDraft
import site.hisaab.app.core.Money
import site.hisaab.app.core.SplitException
import site.hisaab.app.core.SplitMode
import site.hisaab.app.core.currencyOf
import site.hisaab.app.data.ApiException
import site.hisaab.app.data.Category
import site.hisaab.app.data.Endpoints
import site.hisaab.app.data.ExpenseDetail
import site.hisaab.app.data.GroupPage
import site.hisaab.app.data.HisaabJson
import site.hisaab.app.data.Member
import site.hisaab.app.data.Outcome
import site.hisaab.app.data.Problem
import site.hisaab.app.ui.LocalUi
import site.hisaab.app.ui.Route
import site.hisaab.app.ui.components.AmountField
import site.hisaab.app.ui.components.AppIcon
import site.hisaab.app.ui.components.Avatar
import site.hisaab.app.ui.components.BoxedAmount
import site.hisaab.app.ui.components.Choice
import site.hisaab.app.ui.components.Confirm
import site.hisaab.app.ui.components.CurrencySheet
import site.hisaab.app.ui.components.DateDialog
import site.hisaab.app.ui.components.EmptyState
import site.hisaab.app.ui.components.Field
import site.hisaab.app.ui.components.LoadingRows
import site.hisaab.app.ui.components.Panel
import site.hisaab.app.ui.components.PanelList
import site.hisaab.app.ui.components.PickSheet
import site.hisaab.app.ui.components.PrimaryButton
import site.hisaab.app.ui.components.ScreenPadding
import site.hisaab.app.ui.components.SectionTitle
import site.hisaab.app.ui.components.Segments
import site.hisaab.app.ui.components.TopBar
import site.hisaab.app.ui.components.categoryIcon
import site.hisaab.app.ui.load
import site.hisaab.app.ui.theme.hisaab
import site.hisaab.app.ui.pretty
import site.hisaab.app.ui.rememberAction

val DraftSaver: Saver<ExpenseDraft, String> =
  Saver(save = { HisaabJson.encodeToString(ExpenseDraft.serializer(), it) }, restore = { HisaabJson.decodeFromString(ExpenseDraft.serializer(), it) })

@Composable
fun ExpenseFormScreen(groupId: String, expenseId: String?) {
  val ui = LocalUi.current
  val page = load(Endpoints.group(groupId))
  val categories = load(Endpoints.categories(groupId))
  val group = page.value

  Column(Modifier.fillMaxSize().navigationBarsPadding().imePadding()) {
    if (expenseId == null) {
      if (group == null) {
        TopBar("Add expense", onBack = ui::back)
        Column(Modifier.padding(ScreenPadding)) { if (page.error == null) LoadingRows(4) else GroupProblem(page) }
      } else {
        Form(group, categories.value.orEmpty(), null)
      }
    } else {
      val expense = load(Endpoints.expense(expenseId))
      val detail = expense.value
      if (group == null || detail == null) {
        TopBar("Edit expense", onBack = ui::back)
        val error = page.error ?: expense.error
        Column(Modifier.padding(ScreenPadding)) {
          if (error == null) LoadingRows(4)
          else EmptyState(R.drawable.ic_cloud_off, "Couldn't open this expense", error.message.orEmpty()) { PrimaryButton("Try again", { page.retry(); expense.retry() }) }
        }
      } else {
        // The version the form was opened with, so a refresh behind it cannot hide a conflict.
        val opened = rememberSaveable(expenseId, saver = DetailSaver) { detail }
        Form(group, categories.value.orEmpty(), opened)
      }
    }
  }
}

private val DetailSaver: Saver<ExpenseDetail, String> =
  Saver(save = { HisaabJson.encodeToString(ExpenseDetail.serializer(), it) }, restore = { HisaabJson.decodeFromString(ExpenseDetail.serializer(), it) })

@Composable
private fun androidx.compose.foundation.layout.ColumnScope.Form(page: GroupPage, categories: List<Category>, editing: ExpenseDetail?) {
  val ui = LocalUi.current
  val group = page.group
  val original = rememberSaveable(saver = DraftSaver) {
    if (editing != null) ExpenseDraft.of(editing) else ExpenseDraft.new(group.viewer.userId, group.members.map { it.userId }, group.currency, LocalDate.now())
  }
  var draft by rememberSaveable(stateSaver = DraftSaver) { mutableStateOf(original) }
  val saving = rememberAction()
  var tried by rememberSaveable { mutableStateOf(false) }
  var refusal by rememberSaveable { mutableStateOf<String?>(null) }
  var conflict by rememberSaveable { mutableStateOf(false) }
  var picking by remember { mutableStateOf<String?>(null) }
  var leaving by remember { mutableStateOf(false) }
  val focus = remember { FocusRequester() }
  val dirty = draft != original
  // Someone who has since left still owns their part of an old expense.
  val people =
    remember(group.members, editing) {
      val current = group.members.mapTo(HashSet()) { it.userId }
      val left = (editing?.payers.orEmpty() + editing?.splits.orEmpty()).filter { it.userId !in current }.distinctBy { it.userId }
      group.members + left.map { Member(it.userId, it.user.name ?: "Former member", imageUrl = it.user.imageUrl) }
    }
  fun change(next: ExpenseDraft) {
    draft = next
    refusal = null
  }
  fun leave() = if (dirty && !saving.busy) leaving = true else ui.back()
  fun save() {
    tried = true
    if (draft.problem(group.currency) != null) {
      ui.rejectFeel()
      return
    }
    val input = draft.toInput(group.id, group.currency, editing)
    var queued = false
    saving.run(
      onError = { error ->
        if (error.problem == Problem.Conflict) conflict = true else refusal = error.message
        true
      },
      onDone = {
        ui.back()
        ui.say(if (queued) "Saved on this phone. It will be sent when you're online." else if (editing == null) "Expense added." else "Expense updated.")
      },
    ) {
      if (editing != null) {
        ui.repository.updateExpense(editing.id, input)
      } else {
        when (val outcome = ui.repository.addExpense(input)) {
          Outcome.Sent -> Unit
          Outcome.Queued -> queued = true
          is Outcome.Refused -> throw ApiException(Problem.Rejected, outcome.message)
        }
      }
    }
  }
  BackHandler(enabled = dirty || saving.busy) { if (!saving.busy) leave() }
  LaunchedEffect(Unit) { if (editing == null && draft.amount.isEmpty()) focus.requestFocus() }

  TopBar(if (editing == null) "Add expense" else "Edit expense", onBack = ::leave)
  Column(
    Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = ScreenPadding).padding(bottom = 24.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
      Choice(draft.currency, false, { picking = "currency" })
      AmountField(
        draft.amount,
        { change(draft.copy(amount = it)) },
        "Amount in ${currencyOf(draft.currency).name}",
        Modifier.weight(1f).focusRequester(focus),
        style = MaterialTheme.typography.displayMedium,
        align = TextAlign.Start,
      )
    }
    Field(draft.description, { change(draft.copy(description = it)) }, "What was it for?", error = "Give it a short name".takeIf { tried && draft.description.isBlank() })

    AnimatedVisibility(draft.currency != group.currency) {
      Panel {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp).heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          Column(Modifier.weight(1f)) {
            Text("1 ${draft.currency} in ${group.currency}", style = MaterialTheme.typography.titleSmall)
            val rate = draft.rateValue()
            if (rate != null && draft.total > 0) {
              val converted = convert(draft.total, draft.currency, group.currency, rate)
              Text("About ${Money.format(converted, group.currency)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
          }
          BoxedAmount(draft.rate, { change(draft.copy(rate = it)) }, "Exchange rate")
        }
      }
    }

    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      val category = categories.find { it.id == draft.categoryId } ?: editing?.category?.takeIf { it.id == draft.categoryId }
      Choice(category?.label ?: "Category", false, { picking = "category" }, Modifier.weight(1f), icon = categoryIcon(category?.key))
      Choice(LocalDate.parse(draft.day).pretty(), false, { picking = "date" }, Modifier.weight(1f), icon = R.drawable.ic_calendar)
    }

    SectionTitle("Paid by") {
      TextButton({ picking = "payers" }) { Text(if (draft.payers.size > 1) "Change" else "Choose") }
    }
    PanelList(people.filter { it.userId in draft.payers }) { member ->
      PersonLine(member, page) {
        if (draft.payers.size > 1) BoxedAmount(draft.paid[member.userId].orEmpty(), { change(draft.copy(paid = draft.paid + (member.userId to it))) }, "Paid by ${member.name}")
        else Text(Money.format(draft.total, draft.currency), style = MaterialTheme.typography.titleMedium)
      }
    }

    SectionTitle("Split") {
      val all = people.all { it.userId in draft.included }
      TextButton({ change(draft.copy(included = if (all) setOf(group.viewer.userId) else people.mapTo(LinkedHashSet()) { it.userId })) }) { Text(if (all) "Only me" else "Everyone") }
    }
    Segments(SplitMode.entries.map { it to it.label }, draft.mode, { ui.tick(); change(draft.copy(mode = it)) })
    val shares = remember(draft) { try { draft.preview() } catch (_: SplitException) { emptyMap() } }
    PanelList(people) { member -> SplitLine(member, page, draft, shares[member.userId], ::change) }

    Field(draft.notes, { change(draft.copy(notes = it)) }, "Notes", singleLine = false, maxLength = 1000)
  }

  // Always in view, so what is missing never has to be looked for.
  HorizontalDivider(color = MaterialTheme.hisaab.hairline)
  Column(Modifier.fillMaxWidth().animateContentSize().padding(horizontal = ScreenPadding, vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
    val problem = refusal ?: draft.problem(group.currency).takeIf { tried || (draft.total > 0 && draft.description.isNotBlank()) }
    if (problem != null) {
      Text(problem, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, style = MaterialTheme.typography.bodySmall, color = if (tried || refusal != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
    }
    PrimaryButton(if (editing == null) "Add expense" else "Save changes", ::save, Modifier.fillMaxWidth(), busy = saving.busy)
  }

  when (picking) {
    "currency" -> CurrencySheet(draft.currency, { picking = null }) { change(draft.copy(currency = it, rate = if (it == draft.currency) draft.rate else "")) }
    "category" -> PickSheet("Category", categories, { it.id == draft.categoryId }, { picking = null }, { change(draft.copy(categoryId = it.id.takeIf { id -> id != draft.categoryId })) }, { it.label }, leading = { AppIcon(categoryIcon(it.key), null) })
    "date" -> DateDialog(LocalDate.parse(draft.day), { change(draft.copy(day = it.toString())) }, { picking = null })
    "payers" -> PayersSheet(people, page, draft.payers, { picking = null }) { change(draft.copy(payers = it)) }
  }
  if (leaving) Confirm(if (editing == null) "Discard this expense?" else "Discard your changes?", "What you typed will be lost.", "Discard", ui::back, { leaving = false })
  if (conflict) {
    Confirm("Someone else changed this", "This expense was edited after you opened it. Open the latest version and make your change there.", "Open latest", {
      ui.back()
      if (editing != null) ui.open(Route.Expense(editing.id))
    }, { conflict = false }, danger = false)
  }
}

private fun convert(minor: Long, from: String, to: String, rate: Double): Long =
  java.math.BigDecimal.valueOf(minor, currencyOf(from).exponent).multiply(java.math.BigDecimal.valueOf(rate)).movePointRight(currencyOf(to).exponent).setScale(0, java.math.RoundingMode.HALF_UP).toLong()

@Composable
private fun PersonLine(member: Member, page: GroupPage, trailing: @Composable () -> Unit) {
  Row(Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
    Avatar(member.name, member.imageUrl, size = 32.dp)
    Text(displayName(member, page), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
    trailing()
  }
}

private fun displayName(member: Member, page: GroupPage) = if (member.userId == page.group.viewer.userId) "You" else member.name

@Composable
private fun SplitLine(member: Member, page: GroupPage, draft: ExpenseDraft, share: Long?, onChange: (ExpenseDraft) -> Unit) {
  val id = member.userId
  val on = id in draft.included
  Row(Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(end = 16.dp), verticalAlignment = Alignment.CenterVertically) {
    Row(
      Modifier.weight(1f)
        .toggleable(on, role = Role.Checkbox) { onChange(draft.copy(included = if (it) draft.included + id else draft.included - id)) }
        .heightIn(min = 64.dp)
        .padding(start = 16.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      Checkbox(on, null)
      Column {
        Text(displayName(member, page), style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (on && draft.mode != SplitMode.Equal && draft.mode != SplitMode.Exact && share != null) {
          Text(Money.format(share, draft.currency), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
      }
    }
    if (on) {
      when (draft.mode) {
        SplitMode.Equal -> Text(Money.format(share ?: 0, draft.currency), style = MaterialTheme.typography.titleMedium)
        SplitMode.Exact -> BoxedAmount(draft.exact[id].orEmpty(), { onChange(draft.copy(exact = draft.exact + (id to it))) }, "Amount for ${member.name}")
        SplitMode.Percent -> BoxedAmount(draft.percent[id].orEmpty(), { onChange(draft.copy(percent = draft.percent + (id to it))) }, "Percent for ${member.name}", suffix = "%")
        SplitMode.Shares -> {
          val count = draft.shares[id] ?: 1
          fun set(next: Int) = onChange(draft.copy(shares = draft.shares + (id to next.coerceIn(0, 999))))
          IconButton({ set(count - 1) }, enabled = count > 0) { AppIcon(R.drawable.ic_minus, "Fewer shares for ${member.name}", size = 16.dp) }
          Box(Modifier.heightIn(min = 24.dp), contentAlignment = Alignment.Center) { Text("$count", style = MaterialTheme.typography.titleMedium) }
          IconButton({ set(count + 1) }) { AppIcon(R.drawable.ic_plus, "More shares for ${member.name}", size = 16.dp) }
        }
      }
    }
  }
}

@Composable
private fun PayersSheet(people: List<Member>, page: GroupPage, chosen: Set<String>, onDismiss: () -> Unit, onChange: (Set<String>) -> Unit) {
  site.hisaab.app.ui.components.Sheet("Who paid?", onDismiss) { close ->
    var several by rememberSaveable { mutableStateOf(chosen.size > 1) }
    Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
      people.forEach { member ->
        val on = member.userId in chosen
        Row(
          Modifier.fillMaxWidth()
            .clickable {
              if (several) {
                val next = if (on) chosen - member.userId else chosen + member.userId
                if (next.isNotEmpty()) onChange(next)
              } else {
                onChange(setOf(member.userId))
                close()
              }
            }
            .heightIn(min = 64.dp)
            .padding(horizontal = 24.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
          Avatar(member.name, member.imageUrl)
          Text(displayName(member, page), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
          if (several) Checkbox(on, null) else if (on) AppIcon(R.drawable.ic_check, "Selected")
        }
      }
      if (several) PrimaryButton("Done", close, Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp))
      else TextButton({ several = true }, Modifier.padding(horizontal = 16.dp)) { Text("More than one person paid") }
    }
  }
}
