package site.hisaab.app.ui.screens

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import site.hisaab.app.core.currencyOf
import site.hisaab.app.data.ApiException
import site.hisaab.app.data.Balances
import site.hisaab.app.data.Endpoints
import site.hisaab.app.data.GroupPage
import site.hisaab.app.data.Outcome
import site.hisaab.app.data.PaymentInput
import site.hisaab.app.data.Problem
import site.hisaab.app.ui.LocalUi
import site.hisaab.app.ui.Route
import site.hisaab.app.ui.components.AmountField
import site.hisaab.app.ui.components.Avatar
import site.hisaab.app.ui.components.Choice
import site.hisaab.app.ui.components.DateDialog
import site.hisaab.app.ui.components.Field
import site.hisaab.app.ui.components.ListRow
import site.hisaab.app.ui.components.LoadingRows
import site.hisaab.app.ui.components.Notice
import site.hisaab.app.ui.components.PanelList
import site.hisaab.app.ui.components.PickSheet
import site.hisaab.app.ui.components.Eyebrow
import site.hisaab.app.ui.components.HoldButton
import site.hisaab.app.ui.components.LitCard
import site.hisaab.app.ui.components.ScreenPadding
import site.hisaab.app.ui.components.SectionTitle
import site.hisaab.app.ui.components.TopBar
import site.hisaab.app.ui.load
import site.hisaab.app.ui.theme.hisaab
import site.hisaab.app.ui.theme.Tone
import site.hisaab.app.ui.theme.Type
import site.hisaab.app.ui.theme.money
import site.hisaab.app.ui.pretty
import site.hisaab.app.ui.rememberAction

@Composable
fun SettleScreen(route: Route.Settle) {
  val ui = LocalUi.current
  val page = load(Endpoints.group(route.groupId))
  val data = page.value
  Column(Modifier.fillMaxSize().navigationBarsPadding().imePadding()) {
    TopBar("Settle up", onBack = ui::back)
    if (data == null) Column(Modifier.padding(ScreenPadding)) { if (page.error == null) LoadingRows(3) else GroupProblem(page) } else Form(data, route)
  }
}

@Composable
private fun androidx.compose.foundation.layout.ColumnScope.Form(page: GroupPage, route: Route.Settle) {
  val ui = LocalUi.current
  val group = page.group
  val viewer = group.viewer.userId
  val debts = (if (group.simplifyDebts) page.balances.simplified else page.balances.pairwise).filter { it.fromUserId == viewer || it.toUserId == viewer }
  val first = debts.firstOrNull().takeIf { route.fromUserId == null }
  val id = rememberSaveable { Ids.new() }
  var from by rememberSaveable { mutableStateOf(route.fromUserId ?: first?.fromUserId ?: viewer) }
  var to by rememberSaveable { mutableStateOf(route.toUserId ?: first?.toUserId ?: group.members.firstOrNull { it.userId != viewer }?.userId) }
  var amount by rememberSaveable { mutableStateOf(Money.toInput(if (route.amountMinor > 0) route.amountMinor else first?.amountMinor ?: 0, group.currency)) }
  var method by rememberSaveable { mutableStateOf("UPI") }
  var day by rememberSaveable { mutableStateOf(LocalDate.now().toString()) }
  var note by rememberSaveable { mutableStateOf("") }
  var refusal by rememberSaveable { mutableStateOf<String?>(null) }
  var tried by rememberSaveable { mutableStateOf(false) }
  var picking by remember { mutableStateOf<String?>(null) }
  val saving = rememberAction()

  val minor = Money.parse(amount, group.currency) ?: 0
  val problem =
    when {
      to == null -> "Invite someone to the group first."
      from == to -> "Pick two different people."
      minor <= 0 -> "Enter an amount greater than zero."
      minor > MAX_AMOUNT_MINOR -> "That amount is too large."
      else -> null
    }
  val owed = (page.balances.simplified + page.balances.pairwise).filter { it.fromUserId == from && it.toUserId == to }.maxOfOrNull { it.amountMinor }
  fun use(debt: Balances.Transfer) {
    from = debt.fromUserId
    to = debt.toUserId
    amount = Money.toInput(debt.amountMinor, group.currency)
    refusal = null
  }
  fun save() {
    tried = true
    val receiver = to
    if (problem != null || receiver == null) return ui.rejectFeel()
    var queued = false
    saving.run(
      onError = { refusal = it.message; true },
      onDone = {
        ui.back()
        ui.say(if (queued) "Saved on this phone. It will be sent when you're online." else "Payment of ${Money.format(minor, group.currency)} recorded.")
      },
    ) {
      val input = PaymentInput(id, group.id, from, receiver, minor, group.currency, day, method, note.trim())
      when (val outcome = ui.repository.addPayment(input, "${nameOf(from, page).sentence()} paid ${nameOf(receiver, page)}")) {
        Outcome.Sent -> Unit
        Outcome.Queued -> queued = true
        is Outcome.Refused -> throw ApiException(Problem.Rejected, outcome.message)
      }
    }
  }

  Column(
    Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = ScreenPadding).padding(bottom = 24.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    if (debts.size > 1) {
      SectionTitle("Suggested")
      Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        debts.forEach { debt ->
          val other = if (debt.fromUserId == viewer) debt.toName else debt.fromName
          Choice("${if (debt.fromUserId == viewer) "Pay" else "From"} $other ${Money.format(debt.amountMinor, group.currency)}", debt.fromUserId == from && debt.toUserId == to, { ui.tick(); use(debt) })
        }
      }
    }
    PanelList(listOf("from" to from, "to" to to)) { (side, userId) ->
      val member = group.members.find { it.userId == userId }
      ListRow(
        onClick = { picking = side },
        leading = { Avatar(member?.name, member?.imageUrl) },
        title = if (userId == null) "Choose" else nameOf(userId, page).sentence(),
        subtitle = if (side == "from") "Paid" else "Received",
        trailing = { site.hisaab.app.ui.components.AppIcon(R.drawable.ic_chevron_down, null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
      )
    }
    // Lit by which way the money moves for the person holding the phone.
    val tone = if (to == viewer) Tone.Owed else if (from == viewer) Tone.Owe else Tone.Settled
    LitCard(tone) {
      Eyebrow("Amount", tone)
      Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(currencyOf(group.currency).symbol.trim('\u00A0'), style = Type.display, color = MaterialTheme.hisaab.textDim)
        AmountField(amount, { amount = it; refusal = null }, "Amount in ${currencyOf(group.currency).name}", Modifier.weight(1f), Type.display, TextAlign.Start)
      }
    }
    // Not an error: people round up, or pay ahead.
    Notice(if (owed != null && minor > owed) "That's ${Money.format(minor - owed, group.currency)} more than is owed. The rest becomes credit." else null, icon = R.drawable.ic_alert)
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      METHODS.forEach { (key, label) -> Choice(label, method == key, { ui.tick(); method = key }) }
    }
    Choice(LocalDate.parse(day).pretty(), false, { picking = "date" }, icon = R.drawable.ic_calendar)
    Field(note, { note = it }, "Note", maxLength = 280)
    Text("Hisaab only keeps a record. Send the money with your usual app.", style = Type.caption, color = MaterialTheme.hisaab.textDim)
  }
  HorizontalDivider(color = MaterialTheme.hisaab.hairline)
  Column(Modifier.fillMaxWidth().animateContentSize().padding(horizontal = ScreenPadding, vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
    val message = refusal ?: problem.takeIf { tried }
    if (message != null) Text(message, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
    // A payment changes two people's balances, so it is held, not tapped.
    HoldButton(
      "Hold to record payment",
      ::save,
      Modifier.fillMaxWidth(),
      busy = saving.busy,
      sweep = MaterialTheme.money.positive,
      confirmTitle = "Record this payment?",
      confirmBody = "${Money.format(minor, group.currency)}, ${nameOf(from, page)} to ${to?.let { nameOf(it, page) } ?: "nobody yet"}.",
      confirmLabel = "Record payment",
      // Anything missing is said as the finger lands, not after the hold.
      canStart = {
        if (problem == null) true
        else {
          tried = true
          ui.rejectFeel()
          false
        }
      },
    )
  }

  when (picking) {
    "date" -> DateDialog(LocalDate.parse(day), { day = it.toString() }, { picking = null })
    "from", "to" -> {
      val side = picking
      PickSheet(if (side == "from") "Who paid?" else "Who received it?", group.members, { it.userId == if (side == "from") from else to }, { picking = null }, {
        // Choosing the person on the other side swaps them, which is nearly always what is meant.
        if (side == "from") { if (it.userId == to) to = from; from = it.userId } else { if (it.userId == from) from = to ?: from; to = it.userId }
        refusal = null
      }, { nameOf(it.userId, page).sentence() }, leading = { Avatar(it.name, it.imageUrl) })
    }
  }
}
