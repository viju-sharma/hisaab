package site.hisaab.app.ui.screens

import android.content.ClipData
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import site.hisaab.app.R
import site.hisaab.app.data.Endpoints
import site.hisaab.app.data.GroupPage
import site.hisaab.app.data.Member
import site.hisaab.app.ui.LocalUi
import site.hisaab.app.ui.Route
import site.hisaab.app.ui.components.AppIcon
import site.hisaab.app.ui.components.Avatar
import site.hisaab.app.ui.components.Confirm
import site.hisaab.app.ui.components.GroupMark
import site.hisaab.app.ui.components.ListRow
import site.hisaab.app.ui.components.LoadingRows
import site.hisaab.app.ui.components.Notice
import site.hisaab.app.ui.components.Panel
import site.hisaab.app.ui.components.PanelList
import site.hisaab.app.ui.components.ScreenPadding
import site.hisaab.app.ui.components.SecondaryButton
import site.hisaab.app.ui.components.SectionTitle
import site.hisaab.app.ui.components.Sheet
import site.hisaab.app.ui.components.TopBar
import site.hisaab.app.ui.load
import site.hisaab.app.ui.rememberAction

@Composable
fun GroupSettingsScreen(id: String) {
  val ui = LocalUi.current
  val page = load(Endpoints.group(id))
  val data = page.value
  Column(Modifier.fillMaxSize()) {
    TopBar("Group settings", onBack = ui::back)
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = ScreenPadding).padding(bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
      if (data == null) {
        if (page.error == null) LoadingRows() else GroupProblem(page)
      } else {
        Notice(page.staleNotice, action = "Retry", onAction = page::retry)
        Settings(data)
      }
    }
  }
}

@Composable
private fun Settings(page: GroupPage) {
  val ui = LocalUi.current
  val group = page.group
  val archived = group.archivedAt != null
  val changing = rememberAction()
  var simplify by remember(group.simplifyDebts) { mutableStateOf(group.simplifyDebts) }
  var managing by remember { mutableStateOf<Member?>(null) }
  var confirm by remember { mutableStateOf<String?>(null) }

  Panel {
    ListRow(
      onClick = if (group.canManage && !archived) ({ ui.open(Route.GroupForm(group.id)) }) else null,
      leading = { GroupMark(group.name, group.colorKey, size = 44.dp) },
      title = group.name,
      subtitle = group.description?.ifBlank { null } ?: "Amounts in ${group.currency}",
      trailing = { if (group.canManage && !archived) AppIcon(R.drawable.ic_pencil, "Edit group", tint = MaterialTheme.colorScheme.onSurfaceVariant) },
    )
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    Toggle(
      "Simplify debts",
      if (group.canManage) "Fewer payments, same totals" else "Only the owner and admins can change this",
      simplify,
      group.canManage && !archived && !changing.busy,
    ) { on ->
      simplify = on
      changing.run(onError = { simplify = !on; false }) { ui.repository.setSimplify(group.id, on) }
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    ListRow(onClick = { ui.open(Route.Recurring(group.id)) }, title = "Repeating expenses", trailing = { AppIcon(R.drawable.ic_chevron_right, null, tint = MaterialTheme.colorScheme.onSurfaceVariant) })
  }

  if (!archived) Invite(page)

  SectionTitle("${group.members.size} ${if (group.members.size == 1) "person" else "people"}")
  PanelList(group.members) { member ->
    val me = member.userId == group.viewer.userId
    val mayManage = !me && !archived && group.canManage && member.role != "OWNER"
    ListRow(
      onClick = if (mayManage) ({ managing = member }) else null,
      leading = { Avatar(member.name, member.imageUrl) },
      title = if (me) "${member.name} (you)" else member.name,
      subtitle = member.email.takeIf { it != member.name },
      trailing = {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          if (member.role != "MEMBER") Text(member.role.lowercase().sentence(), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
          if (mayManage) AppIcon(R.drawable.ic_more, "Manage ${member.name}", tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
      },
    )
  }

  Column(Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
    if (group.isOwner) {
      SecondaryButton(if (archived) "Bring group back" else "Archive group", { confirm = if (archived) "unarchive" else "archive" }, Modifier.fillMaxWidth(), enabled = !changing.busy, icon = R.drawable.ic_archive)
    }
    if (group.isOwner && group.members.size > 1) {
      Text("To leave, first make someone else the owner: tap their name above.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    } else if (!group.isOwner) {
      SecondaryButton("Leave group", { confirm = "leave" }, Modifier.fillMaxWidth(), enabled = !changing.busy, icon = R.drawable.ic_log_out, danger = true)
    }
  }

  when (confirm) {
    "archive" -> Confirm("Archive ${group.name}?", "It moves out of the way and nobody can add to it. Nothing is deleted, and you can bring it back.", "Archive", {
      changing.run(onDone = { ui.tab(Route.Home); ui.say("${group.name} archived.") }) { ui.repository.setArchived(group.id, true) }
    }, { confirm = null }, danger = false)
    "unarchive" -> Confirm("Bring ${group.name} back?", "Everyone in it can add expenses again.", "Bring back", { changing.run { ui.repository.setArchived(group.id, false) } }, { confirm = null }, danger = false)
    "leave" -> Confirm("Leave ${group.name}?", "You will stop seeing it. You can only leave once you're settled up.", "Leave", {
      changing.run(onDone = { ui.tab(Route.Home); ui.say("You left ${group.name}.") }) { ui.repository.leaveGroup(group.id) }
    }, { confirm = null })
  }
  managing?.let { member -> MemberSheet(member, page) { managing = null } }
}

@Composable
private fun Invite(page: GroupPage) {
  val ui = LocalUi.current
  val group = page.group
  val invite = group.invite
  val context = LocalContext.current
  val clipboard = LocalClipboard.current
  val scope = rememberCoroutineScope()
  val making = rememberAction()
  var confirm by remember { mutableStateOf(false) }
  SectionTitle("Invite people")
  Panel {
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
      if (invite == null) {
        Text("There's no invite for this group right now.", style = MaterialTheme.typography.bodyMedium)
        if (group.canManage) SecondaryButton("Make an invite", { making.run { ui.repository.rotateInvite(group.id) } }, Modifier.fillMaxWidth(), enabled = !making.busy, icon = R.drawable.ic_link)
      } else {
        Column {
          Text("Code", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
          Text(invite.code, style = MaterialTheme.typography.headlineLarge)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          SecondaryButton("Share", { shareText(context, inviteText(page, invite.code, invite.token)) }, Modifier.weight(1f), icon = R.drawable.ic_share)
          SecondaryButton("Copy link", {
            scope.launch {
              clipboard.setClipEntry(ClipEntry(ClipData.newPlainText("Invite", "https://www.hisaab.site/join/${invite.token}")))
              // Newer phones show their own confirmation.
              if (android.os.Build.VERSION.SDK_INT < 33) ui.say("Link copied.")
            }
          }, Modifier.weight(1f), icon = R.drawable.ic_copy)
        }
        if (group.canManage) TextButton({ confirm = true }, enabled = !making.busy) { Text("Replace this invite") }
      }
    }
  }
  if (confirm) Confirm("Replace the invite?", "The current code and link stop working at once. People already in the group stay.", "Replace", { making.run(onDone = { ui.say("New invite ready.") }) { ui.repository.rotateInvite(group.id) } }, { confirm = false })
}

@Composable
private fun MemberSheet(member: Member, page: GroupPage, onDismiss: () -> Unit) {
  val ui = LocalUi.current
  val group = page.group
  val changing = rememberAction()
  var confirm by remember { mutableStateOf<String?>(null) }
  Sheet(member.name, onDismiss) { close ->
    Column(Modifier.padding(bottom = 24.dp)) {
      if (group.isOwner) {
        ListRow(onClick = { changing.run(onDone = close) { ui.repository.setRole(group.id, member.userId, if (member.role == "ADMIN") "MEMBER" else "ADMIN") } }, leading = { AppIcon(R.drawable.ic_shield, null) }, title = if (member.role == "ADMIN") "Remove as admin" else "Make admin", subtitle = "Admins can edit the group and remove people")
        ListRow(onClick = { confirm = "owner" }, leading = { AppIcon(R.drawable.ic_user, null) }, title = "Make owner", subtitle = "You become an admin")
      }
      ListRow(onClick = { confirm = "remove" }, leading = { AppIcon(R.drawable.ic_trash, null, tint = MaterialTheme.colorScheme.error) }, title = "Remove from group", subtitle = "Only once their balance is settled")
    }
    when (confirm) {
      "owner" -> Confirm("Make ${member.name} the owner?", "Only they will be able to archive the group or pass it on.", "Make owner", { changing.run(onDone = close) { ui.repository.transferOwnership(group.id, member.userId) } }, { confirm = null })
      "remove" -> Confirm("Remove ${member.name}?", "They stop seeing this group. Past expenses stay as they are.", "Remove", { changing.run(onDone = close) { ui.repository.removeMember(group.id, member.userId) } }, { confirm = null })
    }
  }
}
