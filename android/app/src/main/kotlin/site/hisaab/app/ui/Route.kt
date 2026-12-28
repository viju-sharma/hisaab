package site.hisaab.app.ui

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

@Serializable
sealed interface Route : NavKey {
  @Serializable data object Home : Route

  @Serializable data object People : Route

  @Serializable data object Activity : Route

  @Serializable data object Account : Route

  @Serializable data object Notifications : Route

  @Serializable data class Join(val code: String?) : Route

  @Serializable data class Group(val id: String, val tab: Int = 0) : Route

  @Serializable data class GroupSettings(val id: String) : Route

  @Serializable data class GroupForm(val id: String?) : Route

  @Serializable data class Recurring(val groupId: String) : Route

  @Serializable data class RecurringForm(val groupId: String) : Route

  @Serializable data class Expense(val id: String) : Route

  @Serializable data class ExpenseForm(val groupId: String, val expenseId: String?) : Route

  @Serializable
  data class Settle(
    val groupId: String,
    val fromUserId: String? = null,
    val toUserId: String? = null,
    val amountMinor: Long = 0,
  ) : Route
}
