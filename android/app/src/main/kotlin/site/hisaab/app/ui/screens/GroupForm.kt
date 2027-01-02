package site.hisaab.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import site.hisaab.app.R
import site.hisaab.app.core.Ids
import site.hisaab.app.core.currencyOf
import site.hisaab.app.data.ApiException
import site.hisaab.app.data.Endpoints
import site.hisaab.app.data.GroupDetail
import site.hisaab.app.data.GroupInput
import site.hisaab.app.data.InvitePreview
import site.hisaab.app.data.Problem
import site.hisaab.app.ui.LocalUi
import site.hisaab.app.ui.Route
import site.hisaab.app.ui.components.AppIcon
import site.hisaab.app.ui.components.Choice
import site.hisaab.app.ui.components.CurrencySheet
import site.hisaab.app.ui.components.EmptyState
import site.hisaab.app.ui.components.Field
import site.hisaab.app.ui.components.GROUP_COLORS
import site.hisaab.app.ui.components.GroupMark
import site.hisaab.app.ui.components.ListRow
import site.hisaab.app.ui.components.LoadingRows
import site.hisaab.app.ui.components.Panel
import site.hisaab.app.ui.components.PrimaryButton
import site.hisaab.app.ui.components.RowDivider
import site.hisaab.app.ui.components.ScreenPadding
import site.hisaab.app.ui.components.SectionTitle
import site.hisaab.app.ui.components.TopBar
import site.hisaab.app.ui.components.groupColors
import site.hisaab.app.ui.load
import site.hisaab.app.ui.theme.hisaab
import site.hisaab.app.ui.rememberAction

private val TYPES = listOf("HOME" to "Home", "TRIP" to "Trip", "COUPLE" to "Couple", "EVENT" to "Event", "PROJECT" to "Project", "OTHER" to "Other")

@Composable
fun GroupFormScreen(id: String?) {
  val ui = LocalUi.current
  Column(Modifier.fillMaxSize().navigationBarsPadding().imePadding()) {
    TopBar(if (id == null) "New group" else "Edit group", onBack = ui::back)
    if (id == null) {
      val me = load(Endpoints.me).value
      Form(null, me?.defaultCurrency)
    } else {
      val page = load(Endpoints.group(id))
      val group = page.value?.group
      if (group == null) Column(Modifier.padding(ScreenPadding)) { if (page.error == null) LoadingRows(3) else GroupProblem(page) } else Form(group, null)
    }
  }
}

@Composable
private fun androidx.compose.foundation.layout.ColumnScope.Form(group: GroupDetail?, defaultCurrency: String?) {
  val ui = LocalUi.current
  val id = rememberSaveable { Ids.new() }
  var name by rememberSaveable { mutableStateOf(group?.name.orEmpty()) }
  var description by rememberSaveable { mutableStateOf(group?.description.orEmpty()) }
  var type by rememberSaveable { mutableStateOf(group?.type ?: "OTHER") }
  var color by rememberSaveable { mutableStateOf(group?.colorKey ?: GROUP_COLORS.keys.random()) }
  var chosen by rememberSaveable { mutableStateOf<String?>(null) }
  val currency = group?.currency ?: chosen ?: defaultCurrency ?: "INR"
  var simplify by rememberSaveable { mutableStateOf(group?.simplifyDebts ?: true) }
  var tried by rememberSaveable { mutableStateOf(false) }
  var refusal by rememberSaveable { mutableStateOf<String?>(null) }
  var picking by remember { mutableStateOf(false) }
  val saving = rememberAction()

  fun save() {
    tried = true
    if (name.isBlank()) return ui.rejectFeel()
    var created = ""
    saving.run(
      onError = { refusal = it.message; true },
      onDone = {
        if (group == null) {
          ui.reset(listOf(Route.Home, Route.Group(created)))
          ui.say("${name.trim()} is ready. Invite people to it.")
        } else ui.back()
      },
    ) {
      if (group == null) created = ui.repository.createGroup(GroupInput(id, name.trim(), description.trim(), type, color, currency, simplify))
      // The currency is left out: past expenses were worked out in it.
      else ui.repository.updateGroup(group.id, GroupInput(null, name.trim(), description.trim(), type, color, null, simplify))
    }
  }

  Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = ScreenPadding).padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
      GroupMark(name.ifBlank { "?" }, color, size = 56.dp)
      Field(name, { name = it; refusal = null }, "Group name", Modifier.weight(1f), error = "Give the group a name".takeIf { tried && name.isBlank() }, maxLength = 60, capitalization = KeyboardCapitalization.Words)
    }
    SectionTitle("Colour")
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
      GROUP_COLORS.keys.forEach { key ->
        val (fill, on) = groupColors(key)
        Box(
          Modifier.size(48.dp).selectable(key == color, role = Role.RadioButton) { ui.tick(); color = key }.semantics { contentDescription = key },
          contentAlignment = Alignment.Center,
        ) {
          Box(Modifier.size(32.dp).clip(MaterialTheme.shapes.small).background(fill).then(if (key == color) Modifier.border(2.dp, MaterialTheme.colorScheme.onBackground, MaterialTheme.shapes.small) else Modifier), contentAlignment = Alignment.Center) {
            if (key == color) AppIcon(R.drawable.ic_check, null, size = 16.dp, tint = on)
          }
        }
      }
    }
    SectionTitle("Type")
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) { TYPES.forEach { (key, label) -> Choice(label, key == type, { ui.tick(); type = key }) } }
    Field(description, { description = it }, "Description", singleLine = false, maxLength = 280)
    Panel {
      ListRow(
        onClick = if (group == null) ({ picking = true }) else null,
        title = "Currency",
        subtitle = if (group == null) "Balances are kept in this. It can't be changed later here." else "Set when the group was made",
        trailing = { Text(currency, style = MaterialTheme.typography.labelLarge) },
      )
      if (group == null) {
        RowDivider()
        Toggle("Simplify debts", "Fewer payments, same totals", simplify, true) { simplify = it }
      }
    }
  }
  HorizontalDivider(color = MaterialTheme.hisaab.hairline)
  Column(Modifier.padding(horizontal = ScreenPadding, vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
    refusal?.let { Text(it, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
    PrimaryButton(if (group == null) "Create group" else "Save changes", ::save, Modifier.fillMaxWidth(), busy = saving.busy)
  }
  if (picking) CurrencySheet(currency, { picking = false }) { chosen = it }
}

/** Shows which group a code opens before anyone joins it. */
@Composable
fun JoinScreen(code: String?) {
  val ui = LocalUi.current
  var typed by rememberSaveable { mutableStateOf(code.orEmpty()) }
  var looking by rememberSaveable { mutableStateOf(code) }
  var attempt by remember { mutableStateOf(0) }
  var preview by remember { mutableStateOf<InvitePreview?>(null) }
  var error by remember { mutableStateOf<ApiException?>(null) }
  val joining = rememberAction()

  LaunchedEffect(looking, attempt) {
    val wanted = looking ?: return@LaunchedEffect
    preview = null
    error = null
    try {
      preview = ui.repository.fetch(Endpoints.invite(wanted))
    } catch (failure: ApiException) {
      error = failure
    }
  }
  fun look() {
    // A whole pasted link works as well as the code.
    val cleaned = typed.trim().trimEnd('/').substringAfterLast('/').filter { it.isLetterOrDigit() || it == '-' || it == '_' }
    if (cleaned.length >= 4) {
      looking = cleaned
      attempt++
    } else ui.rejectFeel()
  }

  Column(Modifier.fillMaxSize().navigationBarsPadding().imePadding()) {
    TopBar("Join a group", onBack = ui::back)
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = ScreenPadding), verticalArrangement = Arrangement.spacedBy(16.dp)) {
      val found = preview
      val failure = error
      when {
        found != null -> {
          Column(Modifier.fillMaxWidth().padding(vertical = 32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
            GroupMark(found.groupName, found.colorKey, size = 72.dp)
            Text(found.groupName, style = MaterialTheme.typography.headlineMedium)
            Text("${found.memberCount} ${if (found.memberCount == 1) "person" else "people"} in this group", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
          }
          when {
            found.alreadyMember -> PrimaryButton("Open group", { ui.reset(listOf(Route.Home, Route.Group(found.groupId))) }, Modifier.fillMaxWidth())
            !found.usable -> Text("This invite has ended. Ask someone in the group for a new one.", Modifier.fillMaxWidth(), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
            else ->
              PrimaryButton("Join group", {
                var joined = ""
                joining.run(onDone = { ui.reset(listOf(Route.Home, Route.Group(joined))); ui.say("You're in ${found.groupName}.") }) { joined = ui.repository.joinGroup(looking.orEmpty()) }
              }, Modifier.fillMaxWidth(), busy = joining.busy)
          }
        }
        looking != null && failure == null -> LoadingRows(2)
        failure != null && failure.problem != Problem.NotFound -> EmptyState(R.drawable.ic_cloud_off, "Couldn't check that invite", failure.message.orEmpty()) { PrimaryButton("Try again", { attempt++ }) }
        else -> {
          Text("Enter the code someone sent you, or paste their link.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
          Field(typed, { typed = it; error = null }, "Code or link", error = "That code doesn't match any group.".takeIf { failure != null }, capitalization = KeyboardCapitalization.Characters, imeAction = ImeAction.Go, onDone = ::look)
          PrimaryButton("Continue", ::look, Modifier.fillMaxWidth(), enabled = typed.isNotBlank())
        }
      }
    }
  }
}
