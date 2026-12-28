package site.hisaab.app.data

import android.content.Context
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.store by
  preferencesDataStore("settings", corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() })

enum class ThemeChoice {
  System,
  Light,
  Dark,
}

class Prefs(context: Context) {
  private val store = context.applicationContext.store

  /** Whose data is on this phone. Decides whether a sign-in may see what is cached. */
  val owner: Flow<String?> = store.data.map { it[OWNER] }.distinctUntilChanged()
  val theme: Flow<ThemeChoice> =
    store.data
      .map { prefs -> ThemeChoice.entries.find { it.name == prefs[THEME] } ?: ThemeChoice.System }
      .distinctUntilChanged()
  val askedForNotifications: Flow<Boolean> = store.data.map { it[ASKED] ?: false }.distinctUntilChanged()

  suspend fun setOwner(id: String?) {
    store.edit { if (id == null) it.remove(OWNER) else it[OWNER] = id }
  }

  suspend fun setTheme(choice: ThemeChoice) {
    store.edit { it[THEME] = choice.name }
  }

  suspend fun setAskedForNotifications() {
    store.edit { it[ASKED] = true }
  }

  suspend fun lastAlertAt(): Long? = store.data.first()[LAST_ALERT]

  suspend fun setLastAlertAt(millis: Long) {
    store.edit { it[LAST_ALERT] = millis }
  }

  suspend fun clearPersonal() {
    store.edit {
      it.remove(OWNER)
      it.remove(LAST_ALERT)
    }
  }

  private companion object {
    val OWNER = stringPreferencesKey("owner")
    val THEME = stringPreferencesKey("theme")
    val ASKED = booleanPreferencesKey("asked_notifications")
    val LAST_ALERT = longPreferencesKey("last_alert")
  }
}
