package app.codeg.android.core.datastore

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.edit
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** The new Chats display preference is per profile and leaves other profile keys alone. */
class SessionListPreferencesStoreTest {

    @get:Rule val tmp = TemporaryFolder()

    private fun TestScope.store() = SessionListPreferencesStore(
        PreferenceDataStoreFactory.create(scope = backgroundScope) { tmp.newFile("prefs.preferences_pb").also { it.delete() } },
    )

    @Test
    fun `default is false, values are independent per profile and explicit false sticks`() = runTest {
        val store = store()
        assertFalse(store.showCompleted("A"))
        store.setShowCompleted("A", true)
        assertTrue(store.showCompleted("A"))
        assertFalse(store.showCompleted("B"))
        store.setShowCompleted("A", false)
        assertFalse(store.showCompleted("A"))
        store.setShowCompleted("B", true)
        assertTrue(store.showCompleted("B"))
        assertFalse(store.showCompleted("A"))
    }

    @Test
    fun `the new key does not delete an existing tag filter key`() = runTest {
        val dataStore = PreferenceDataStoreFactory.create(scope = backgroundScope) {
            tmp.newFile("prefs2.preferences_pb").also { it.delete() }
        }
        val tagKey = stringPreferencesKey("tag_filter:A")
        dataStore.edit { it[tagKey] = """{"tagIds":[9]}""" }
        val store = SessionListPreferencesStore(dataStore)
        store.setShowCompleted("A", true)
        assertTrue(store.showCompleted("A"))
        assertEquals("""{"tagIds":[9]}""", dataStore.data.first { it[tagKey] != null }[tagKey])
    }
}
