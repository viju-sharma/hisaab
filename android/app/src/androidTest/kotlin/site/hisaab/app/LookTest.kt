package site.hisaab.app

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.navigation3.runtime.NavKey
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import site.hisaab.app.data.GroupSummary
import site.hisaab.app.data.Person
import site.hisaab.app.ui.BottomBar
import site.hisaab.app.ui.LocalUi
import site.hisaab.app.ui.Route
import site.hisaab.app.ui.Tab
import site.hisaab.app.ui.Ui
import site.hisaab.app.ui.components.AmountField
import site.hisaab.app.ui.components.AppIcon
import site.hisaab.app.ui.components.Avatar
import site.hisaab.app.ui.components.BalanceText
import site.hisaab.app.ui.components.Choice
import site.hisaab.app.ui.components.EmptyState
import site.hisaab.app.ui.components.Eyebrow
import site.hisaab.app.ui.components.Field
import site.hisaab.app.ui.components.GroupMark
import site.hisaab.app.ui.components.HoldButton
import site.hisaab.app.ui.components.HoldConfirm
import site.hisaab.app.ui.components.IconTile
import site.hisaab.app.ui.components.ListRow
import site.hisaab.app.ui.components.LitCard
import site.hisaab.app.ui.components.LoadingRows
import site.hisaab.app.ui.components.LocalBarInset
import site.hisaab.app.ui.components.LocalSheetDepth
import site.hisaab.app.ui.components.Notice
import site.hisaab.app.ui.components.Panel
import site.hisaab.app.ui.components.PanelList
import site.hisaab.app.ui.components.PrimaryButton
import site.hisaab.app.ui.components.RollingMoney
import site.hisaab.app.ui.components.RowDivider
import site.hisaab.app.ui.components.ScreenPadding
import site.hisaab.app.ui.components.SecondaryButton
import site.hisaab.app.ui.components.SectionTitle
import site.hisaab.app.ui.components.Segments
import site.hisaab.app.ui.components.Sheet
import site.hisaab.app.ui.components.SheetDepth
import site.hisaab.app.ui.components.Skeletons
import site.hisaab.app.ui.components.TopBar
import site.hisaab.app.ui.components.bleed
import site.hisaab.app.ui.components.layer
import site.hisaab.app.ui.components.layerRow
import site.hisaab.app.ui.components.recede
import site.hisaab.app.ui.components.velocityTilt
import site.hisaab.app.ui.screens.GroupRow
import site.hisaab.app.ui.screens.Toggle
import site.hisaab.app.ui.screens.Totals
import site.hisaab.app.ui.theme.HisaabTheme
import site.hisaab.app.ui.theme.Tone
import site.hisaab.app.ui.theme.Type
import site.hisaab.app.ui.theme.hisaab
import site.hisaab.app.ui.theme.money

/**
 * Not a pass-or-fail test: it draws the restyled pieces with made-up data, in light and dark and at
 * 160% text, and saves a picture of each so a person can look at them. No account and no server.
 *
 *     ./gradlew :app:connectedDebugAndroidTest
 *     adb exec-out run-as site.hisaab.app.debug tar c -C files look | tar x
 *
 * The scenes are put together from the same building blocks as the real screens (and from Home's
 * own balance card and rows), but they are not the screens: those need data from a server.
 */
@RunWith(AndroidJUnit4::class)
class LookTest {
  @get:Rule val rule = createComposeRule()

  private val groups =
    listOf(
      GroupSummary("g1", "Goa trip", "indigo", expenseCount = 12, members = List(5) { Person("$it") }, myNetMinor = 930000),
      GroupSummary("g2", "Flat 4B", "marigold", expenseCount = 48, members = List(3) { Person("$it") }, myNetMinor = -271950),
      GroupSummary("g3", "Sunday football and a very long name that wraps", "pine", expenseCount = 1, members = List(1) { Person("$it") }, myNetMinor = 0),
      GroupSummary("g4", "Office lunch", "ink", expenseCount = 7, members = List(8) { Person("$it") }, myNetMinor = 580050),
    )

  @Test
  fun pictures() {
    var scene by mutableStateOf("home")
    var dark by mutableStateOf(false)
    var scale by mutableStateOf(1f)
    val instrumentation = InstrumentationRegistry.getInstrumentation()
    val app = instrumentation.targetContext.applicationContext as HisaabApp
    val folder = File(app.filesDir, "look").apply { deleteRecursively(); mkdirs() }

    // Lit cards and skeletons never stop moving, so time is stepped by hand.
    rule.mainClock.autoAdvance = false
    rule.setContent {
      val density = LocalDensity.current
      val haptics = LocalHapticFeedback.current
      val ui = remember { Ui(app.container, mutableStateListOf<NavKey>(Route.Home), SnackbarHostState(), haptics) }
      CompositionLocalProvider(LocalDensity provides Density(density.density, scale), LocalUi provides ui) {
        HisaabTheme(dark) { key(scene, dark, scale) { Scene(scene) } }
      }
    }
    for (isDark in listOf(false, true)) {
      for (size in listOf(1f, 1.6f)) {
        for (name in listOf("home", "home-loading", "group", "settle", "sheet", "dialog", "pieces")) {
          if (size > 1f && name in listOf("home-loading", "dialog")) continue
          dark = isDark
          scale = size
          scene = name
          // In small steps with real pauses: a sheet is its own window and needs real time to arrive.
          repeat(40) {
            rule.mainClock.advanceTimeBy(80)
            Thread.sleep(25)
          }
          val shot = instrumentation.uiAutomation.takeScreenshot()
          File(folder, "${if (isDark) "dark" else "light"}-${if (size > 1f) "160" else "100"}-$name.png").outputStream().use { shot.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
      }
    }
  }

  @Composable
  private fun Scene(name: String) {
    val depth = remember { SheetDepth() }
    // The app's Scaffold sets the text colour; here nothing else would.
    CompositionLocalProvider(LocalSheetDepth provides depth, LocalContentColor provides MaterialTheme.hisaab.text) {
      Box(Modifier.fillMaxSize().background(Color.Black)) {
        Box(Modifier.fillMaxSize().recede { if (depth.count > 0) 1f else 0f }.background(MaterialTheme.hisaab.page)) {
          when (name) {
            "home", "sheet", "dialog" -> Home(loading = false)
            "home-loading" -> Home(loading = true)
            "group" -> Group()
            "settle" -> Settle()
            else -> Pieces()
          }
        }
      }
      if (name == "sheet") {
        Sheet("Paid by", {}) {
          Column(Modifier.padding(horizontal = 8.dp).padding(bottom = 24.dp)) {
            listOf("You", "Asha Menon", "Rohan").forEachIndexed { index, person ->
              ListRow(onClick = {}, leading = { Avatar(person, null) }, title = person, subtitle = "asha@example.com".takeIf { index == 1 }, trailing = { if (index == 0) AppIcon(R.drawable.ic_check, null) })
            }
            Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
              Field("", {}, "Note")
              PrimaryButton("Save", {}, Modifier.fillMaxWidth())
            }
          }
        }
      }
      if (name == "dialog") {
        HoldConfirm("Delete Dinner at Gunpowder?", "Everyone's balance is worked out again without it. You can undo this straight afterwards.", "Hold to delete", {}, {})
      }
    }
  }

  @Composable
  private fun Home(loading: Boolean) {
    Box(Modifier.fillMaxSize()) {
      Column(Modifier.fillMaxSize()) {
        TopBar("Vijender", eyebrow = "Good evening") { IconButton({}) { AppIcon(R.drawable.ic_bell, "Notifications", size = 24.dp) } }
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = ScreenPadding).padding(top = 8.dp, bottom = 112.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
          Skeletons(loading) {
            Totals(groups, loading)
            Column {
              SectionTitle("Groups")
              PanelList(groups) { GroupRow(it) {} }
            }
          }
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SecondaryButton("New group", {}, Modifier.weight(1f), icon = R.drawable.ic_plus)
            SecondaryButton("Join", {}, Modifier.weight(1f), icon = R.drawable.ic_link)
          }
        }
      }
      CompositionLocalProvider(LocalBarInset provides 96.dp) { BottomBar(Tab.Home, {}, Modifier.align(Alignment.BottomCenter)) }
    }
  }

  @Composable
  private fun Group() {
    Column(Modifier.fillMaxSize()) {
      TopBar("", onBack = {}) { IconButton({}) { AppIcon(R.drawable.ic_settings, "Group settings", size = 24.dp) } }
      Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = ScreenPadding).padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(Modifier.padding(horizontal = 8.dp), horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
          GroupMark("Flat 4B", "marigold", size = 56.dp)
          Column(Modifier.weight(1f)) {
            Text("Flat 4B", style = Type.title, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text("3 people · 48 expenses", style = Type.caption, color = MaterialTheme.hisaab.textDim)
          }
        }
        LitCard(Tone.Owe) {
          Eyebrow("You owe", Tone.Owe)
          RollingMoney("₹2,719.50", Type.display, Modifier.padding(top = 8.dp))
          Row(Modifier.padding(top = 24.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SecondaryButton("Settle up", {}, Modifier.weight(1f), icon = R.drawable.ic_handshake)
            SecondaryButton("Invite", {}, Modifier.weight(1f), icon = R.drawable.ic_share)
          }
        }
        Segments(listOf(0 to "Expenses", 1 to "Balances", 2 to "Insights"), 1, {})
        SectionTitle("Everyone")
        val row = rememberLazyListState()
        val people = listOf(Triple("Asha", 410000L, "gets back"), Triple("You", -271950L, "owes"), Triple("Rohan Sharma Iyer", -138050L, "owes"), Triple("Kabir", 0L, ""))
        LazyRow(Modifier.bleed(ScreenPadding), state = row, contentPadding = PaddingValues(horizontal = ScreenPadding), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          items(people) { (name, net, word) ->
            Column(Modifier.velocityTilt(row).width(144.dp).layer().padding(16.dp)) {
              Avatar(name, null)
              Text(name, Modifier.padding(top = 8.dp), style = Type.bodyStrong, maxLines = 1, overflow = TextOverflow.Ellipsis)
              Text(
                if (net == 0L) "settled" else "$word ₹${kotlin.math.abs(net) / 100}.00",
                style = Type.captionStrong,
                color = if (net > 0) MaterialTheme.money.positive else if (net < 0) MaterialTheme.money.negative else MaterialTheme.money.settled,
                maxLines = 2,
              )
            }
          }
        }
        Column {
          SectionTitle("December 2026") { Text("₹18,450.00", Modifier.padding(end = 8.dp), style = Type.caption, color = MaterialTheme.hisaab.textDim) }
          val rows = listOf("Dinner at Gunpowder" to 85000L, "Electricity" to -41250L, "Groceries for the week, and a few other things" to -12000L)
          rows.forEachIndexed { index, (title, impact) ->
            Column(Modifier.layerRow(first = index == 0, last = index == rows.lastIndex)) {
              ListRow(onClick = {}, leading = { IconTile(R.drawable.ic_cat_food) }, title = title, subtitle = "Yesterday · You paid ₹4,250.00 · 2 comments", trailing = { BalanceText(impact, "INR", positive = "you lent", negative = "you borrowed") })
            }
          }
        }
      }
    }
  }

  @Composable
  private fun Settle() {
    Column(Modifier.fillMaxSize()) {
      TopBar("Settle up", onBack = {})
      Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = ScreenPadding).padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        PanelList(listOf("You" to "Paid", "Asha Menon" to "Received")) { (name, side) ->
          ListRow(onClick = {}, leading = { Avatar(name, null) }, title = name, subtitle = side, trailing = { AppIcon(R.drawable.ic_chevron_down, null, tint = MaterialTheme.hisaab.textDim) })
        }
        LitCard(Tone.Owe) {
          Eyebrow("Amount", Tone.Owe)
          Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("₹", style = Type.display, color = MaterialTheme.hisaab.textDim)
            AmountField("2719.50", {}, "Amount", Modifier.weight(1f), Type.display, TextAlign.Start)
          }
        }
        Notice("That's ₹100.00 more than is owed. The rest becomes credit.", icon = R.drawable.ic_alert)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          Choice("UPI", true, {})
          Choice("Cash", false, {})
          Choice("Bank transfer", false, {})
        }
        Choice("Today", false, {}, icon = R.drawable.ic_calendar)
        Field("", {}, "Note")
        Text("Hisaab only keeps a record. Send the money with your usual app.", style = Type.caption, color = MaterialTheme.hisaab.textDim)
      }
      HorizontalDivider(color = MaterialTheme.hisaab.hairline)
      Column(Modifier.fillMaxWidth().padding(horizontal = ScreenPadding, vertical = 16.dp)) {
        HoldButton("Hold to record payment", {}, Modifier.fillMaxWidth(), sweep = MaterialTheme.money.positive)
      }
    }
  }

  @Composable
  private fun Pieces() {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(ScreenPadding), verticalArrangement = Arrangement.spacedBy(16.dp)) {
      LitCard(Tone.Owed) {
        Eyebrow("You are owed", Tone.Owed)
        RollingMoney("₹12,34,56,789.00", Type.display, Modifier.padding(top = 8.dp))
      }
      Field("Dinner", {}, "What was it for?")
      Field("", {}, "Group name", error = "Give the group a name")
      Panel {
        Toggle("Simplify debts", "Fewer payments, same totals", true, true) {}
        RowDivider()
        Toggle("Reminders to settle up", "When you have owed someone for a while", false, true) {}
      }
      Segments(listOf(0 to "System", 1 to "Light", 2 to "Dark"), 0, {})
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        PrimaryButton("Add expense", {}, Modifier.weight(1f))
        SecondaryButton("Delete payment", {}, Modifier.weight(1f), icon = R.drawable.ic_trash, danger = true)
      }
      LoadingRows(2)
      EmptyState(R.drawable.ic_users, "Start with a group", "A flat, a trip, a dinner. Add the people and Hisaab keeps track of who owes whom.") { PrimaryButton("Create a group", {}) }
    }
  }
}
