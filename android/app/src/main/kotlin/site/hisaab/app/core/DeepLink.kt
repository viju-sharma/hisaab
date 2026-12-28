package site.hisaab.app.core

import java.net.URI
import site.hisaab.app.ui.Route

/**
 * Turns a web address, a `hisaab://` link or the path inside a notification into the screens to
 * stack up, so Back from a linked expense goes to its group rather than out of the app.
 */
object DeepLink {
  private val HOSTS = setOf("hisaab.site", "www.hisaab.site")
  private val ID = Regex("[A-Za-z0-9_-]{1,64}")

  fun parse(link: String): List<Route>? {
    val uri = runCatching { URI(link.trim()) }.getOrNull() ?: return null
    val path =
      when (uri.scheme?.lowercase()) {
        null -> uri.path.orEmpty()
        "https", "http" -> if (uri.host?.lowercase() in HOSTS) uri.path.orEmpty() else return null
        "hisaab" -> "/${uri.host.orEmpty()}${uri.path.orEmpty()}"
        else -> return null
      }
    val parts = path.split("/").filter { it.isNotEmpty() }
    if (parts.any { !ID.matches(it) }) return null

    return when (parts.firstOrNull()) {
      null, "dashboard" -> listOf(Route.Home)
      "activity" -> listOf(Route.Activity)
      "notifications" -> listOf(Route.Home, Route.Notifications)
      "settings" -> listOf(Route.Account)
      "join" -> listOf(Route.Home, Route.Join(parts.getOrNull(1)))
      "groups" -> group(parts)
      else -> null
    }
  }

  private fun group(parts: List<String>): List<Route> {
    val id = parts.getOrNull(1) ?: return listOf(Route.Home)
    if (id == "new") return listOf(Route.Home, Route.GroupForm(null))
    val base = listOf(Route.Home)
    return when (parts.getOrNull(2)) {
      "balances" -> base + Route.Group(id, tab = 1)
      "insights" -> base + Route.Group(id, tab = 2)
      "settings" -> base + Route.Group(id) + Route.GroupSettings(id)
      "recurring" -> base + Route.Group(id) + Route.Recurring(id)
      "expenses" ->
        when (val expense = parts.getOrNull(3)) {
          null -> base + Route.Group(id)
          "new" -> base + Route.Group(id) + Route.ExpenseForm(id, null)
          else -> base + Route.Group(id) + Route.Expense(expense)
        }
      else -> base + Route.Group(id)
    }
  }
}
