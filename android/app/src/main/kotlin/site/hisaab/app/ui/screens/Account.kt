package site.hisaab.app.ui.screens

import android.content.ActivityNotFoundException
import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonPrimitive
import site.hisaab.app.BuildConfig
import site.hisaab.app.R
import site.hisaab.app.core.currencyOf
import site.hisaab.app.data.ApiException
import site.hisaab.app.data.Endpoints
import site.hisaab.app.data.Problem
import site.hisaab.app.data.ThemeChoice
import site.hisaab.app.ui.LocalUi
import site.hisaab.app.ui.asState
import site.hisaab.app.ui.components.AppIcon
import site.hisaab.app.ui.components.Avatar
import site.hisaab.app.ui.components.Confirm
import site.hisaab.app.ui.components.CurrencySheet
import site.hisaab.app.ui.components.Field
import site.hisaab.app.ui.components.HoldConfirm
import site.hisaab.app.ui.components.LocalBarInset
import site.hisaab.app.ui.components.ListRow
import site.hisaab.app.ui.components.Notice
import site.hisaab.app.ui.components.Panel
import site.hisaab.app.ui.components.PrimaryButton
import site.hisaab.app.ui.components.RowDivider
import site.hisaab.app.ui.components.ScreenPadding
import site.hisaab.app.ui.components.SecondaryButton
import site.hisaab.app.ui.components.SectionTitle
import site.hisaab.app.ui.components.Segments
import site.hisaab.app.ui.components.Sheet
import site.hisaab.app.ui.components.TopBar
import site.hisaab.app.ui.load
import site.hisaab.app.ui.rememberAction
import site.hisaab.app.ui.theme.Type

@Composable
fun AccountScreen() {
  val ui = LocalUi.current
  val container = ui.container
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val me = load(Endpoints.me)
  val profile = me.value
  val theme = container.prefs.theme.asState(ThemeChoice.System)
  val waiting = ui.repository.outbox.asState(emptyList())
  val saving = rememberAction()
  val leaving = rememberAction()
  val access = rememberNotificationAccess()
  var naming by remember { mutableStateOf(false) }
  var picking by remember { mutableStateOf(false) }
  var confirm by remember { mutableStateOf<String?>(null) }

  fun open(url: String) {
    try {
      context.startActivity(Intent(Intent.ACTION_VIEW, url.toUri()))
    } catch (_: ActivityNotFoundException) {
      ui.say("There's no browser on this phone to open that.")
    }
  }

  Column(Modifier.fillMaxSize()) {
    TopBar("Account")
    Column(
      Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = ScreenPadding).padding(bottom = ScreenPadding + LocalBarInset.current),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      Notice(me.staleNotice.takeIf { profile != null } ?: me.error?.message, action = "Retry", onAction = me::retry)
      Panel {
        ListRow(
          onClick = if (profile != null) ({ naming = true }) else null,
          leading = { Avatar(profile?.name ?: profile?.email, profile?.imageUrl, size = 48.dp) },
          title = profile?.name ?: if (profile == null) "Your account" else "Add your name",
          subtitle = if (profile != null && profile.name == null) "Your groups see you as Someone until you do" else profile?.email,
          trailing = { if (profile != null) AppIcon(R.drawable.ic_pencil, "Edit your name", tint = MaterialTheme.colorScheme.onSurfaceVariant) },
        )
      }

      SectionTitle("Notifications")
      Panel {
        if (!access.allowed) {
          ListRow(
            onClick = access.ask,
            title = "Turned off on this phone",
            subtitle = "Turn on to hear about expenses and payments",
            trailing = { AppIcon(R.drawable.ic_chevron_right, null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
          )
          RowDivider()
        }
        Toggle("New expenses and payments", "Sent to your phones and browsers", profile?.pushEnabled ?: true, profile != null && !saving.busy) { on ->
          ui.tick()
          saving.run { ui.repository.setPreference("pushEnabled", JsonPrimitive(on)) }
        }
        RowDivider()
        Toggle("Reminders to settle up", "When you have owed someone for a while", profile?.remindersEnabled ?: true, profile != null && !saving.busy) { on ->
          ui.tick()
          saving.run { ui.repository.setPreference("remindersEnabled", JsonPrimitive(on)) }
        }
      }

      SectionTitle("Preferences")
      Panel {
        ListRow(
          onClick = { picking = true },
          title = "Default currency",
          subtitle = "For groups you create",
          trailing = { Text(profile?.defaultCurrency.orEmpty(), style = MaterialTheme.typography.labelLarge) },
        )
      }
      Segments(
        listOf(ThemeChoice.System to "System", ThemeChoice.Light to "Light", ThemeChoice.Dark to "Dark"),
        theme,
        { choice ->
          ui.tick()
          scope.launch { container.prefs.setTheme(choice) }
        },
      )

      SectionTitle("About")
      Panel {
        ListRow(onClick = { open("${BuildConfig.API_URL}/privacy") }, title = "Privacy", trailing = { AppIcon(R.drawable.ic_chevron_right, null, tint = MaterialTheme.colorScheme.onSurfaceVariant) })
        RowDivider()
        ListRow(title = "Version", trailing = { Text(BuildConfig.VERSION_NAME, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) })
      }
      Column(Modifier.padding(top = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SecondaryButton("Sign out", { confirm = "out" }, Modifier.fillMaxWidth(), enabled = !leaving.busy, icon = R.drawable.ic_log_out)
        SecondaryButton("Delete account", { confirm = "delete" }, Modifier.fillMaxWidth(), enabled = !leaving.busy, danger = true)
      }
    }
  }

  if (naming && profile != null) {
    Sheet("Your name", { naming = false }) { close ->
      var name by rememberSaveable { mutableStateOf(profile.name.orEmpty()) }
      fun save() {
        if (name.isNotBlank()) saving.run(onDone = close) { container.rename(name.trim()) }
      }
      Column(Modifier.imePadding().padding(horizontal = 24.dp).padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Field(name, { name = it }, "Name", maxLength = 80, capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done, onDone = ::save)
        PrimaryButton("Save", ::save, Modifier.fillMaxWidth(), enabled = name.isNotBlank(), busy = saving.busy)
      }
    }
  }
  if (picking) {
    CurrencySheet(profile?.defaultCurrency, { picking = false }) { code ->
      saving.run(onDone = { ui.say("New groups will use ${currencyOf(code).name}.") }) { ui.repository.setPreference("defaultCurrency", JsonPrimitive(code)) }
    }
  }
  when (confirm) {
    "out" ->
      Confirm(
        "Sign out?",
        if (waiting.isEmpty()) "Your groups stay safe in your account." else "${waiting.size} of your entries haven't been sent yet and will be lost. Connect to the internet first to keep them.",
        "Sign out",
        { leaving.run { container.signOut() } },
        { confirm = null },
        danger = waiting.isNotEmpty(),
      )
    "delete" ->
      HoldConfirm(
        "Delete your account?",
        "You will be signed out everywhere and your profile removed. Expenses you shared stay in your groups, so other people's balances don't change. This can't be undone.",
        "Hold to delete account",
        { leaving.run { container.deleteAccount()?.let { throw ApiException(Problem.Rejected, it) } } },
        { confirm = null },
      )
  }
}

@Composable
fun Toggle(title: String, subtitle: String, on: Boolean, enabled: Boolean, onChange: (Boolean) -> Unit) {
  Row(
    Modifier.fillMaxWidth().toggleable(on, enabled, Role.Switch, onValueChange = onChange).padding(horizontal = 16.dp, vertical = 16.dp),
    horizontalArrangement = Arrangement.spacedBy(16.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Column(Modifier.weight(1f)) {
      Text(title, style = Type.bodyStrong)
      Text(subtitle, style = Type.caption, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    Switch(on, null, enabled = enabled)
  }
}
