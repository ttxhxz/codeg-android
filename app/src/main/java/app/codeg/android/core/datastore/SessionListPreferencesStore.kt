package app.codeg.android.core.datastore

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import kotlinx.coroutines.flow.first
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Whether the Chats list shows completed sessions, kept per server profile. The default is
 * false (matching the desktop), and a read/write failure must never block the UI toggle.
 */
@Singleton
class SessionListPreferencesStore @Inject constructor(
    private val dataStore: DataStore<Preferences>,
) {
    suspend fun showCompleted(profileId: String): Boolean = runCatching {
        dataStore.data.first()[key(profileId)] ?: false
    }.getOrDefault(false)

    suspend fun setShowCompleted(profileId: String, value: Boolean) {
        runCatching {
            dataStore.edit { prefs -> prefs[key(profileId)] = value }
        }
    }

    private fun key(profileId: String) = booleanPreferencesKey("session_list_show_completed:$profileId")
}
