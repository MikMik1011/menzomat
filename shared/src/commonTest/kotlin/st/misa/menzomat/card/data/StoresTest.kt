package st.misa.menzomat.card.data

import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import okio.FileSystem
import st.misa.menzomat.card.data.local.LastDumpStore
import st.misa.menzomat.card.data.preferences.DataStoreSettingsRepository
import st.misa.menzomat.card.data.preferences.decodeSelection
import st.misa.menzomat.card.data.preferences.encodeSelection
import st.misa.menzomat.card.domain.model.AppSettings
import st.misa.menzomat.card.domain.model.ProfileSelection
import st.misa.menzomat.card.domain.model.ThemeMode
import st.misa.menzomat.core.domain.desfire.Aid
import st.misa.menzomat.core.domain.desfire.AppDump
import st.misa.menzomat.core.domain.desfire.CardDump
import st.misa.menzomat.core.domain.desfire.FileType
import st.misa.menzomat.core.domain.desfire.RawFile
import st.misa.menzomat.fake.FullStorage
import st.misa.menzomat.fake.tempFilePath
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class StoresTest {
    private val dump = CardDump(
        uid = "04AABB",
        readAtEpochMillis = 1_700_000_000_000,
        apps = listOf(
            AppDump(
                Aid(0x00000D),
                listOf(
                    RawFile(1, FileType.Backup, size = 3, dataHex = "02011f"),
                    RawFile(3, FileType.Value, error = "Permission denied (0x9D)"),
                ),
            ),
        ),
    )

    private val friendsDump = dump.copy(uid = "04CCDD")

    private fun TestScope.preferences(path: okio.Path = tempFilePath("prefs.preferences_pb")) =
        PreferenceDataStoreFactory.createWithPath(
            corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
            scope = backgroundScope,
            produceFile = { path },
        )

    @Test
    fun `a stored dump survives a round trip`() = runTest {
        val store = LastDumpStore(preferences())
        assertNull(store.dump.first())
        store.save(dump)
        assertEquals(dump, store.dump.first())
    }

    @Test
    fun `clearing removes the stored dump and leaves the settings alone`() = runTest {
        val prefs = preferences()
        val store = LastDumpStore(prefs)
        val settings = DataStoreSettingsRepository(prefs)
        store.save(dump)
        settings.setThemeMode(ThemeMode.Dark)

        assertTrue(store.replace(dump, by = null))

        assertNull(store.dump.first())
        assertEquals(ThemeMode.Dark, settings.settings.first().themeMode)
    }

    @Test
    fun `clearing with nothing stored is harmless`() = runTest {
        val store = LastDumpStore(preferences())
        assertTrue(store.replace(null, by = null))
        assertNull(store.dump.first())
    }

    @Test
    fun `a stored dump is replaced by another one`() = runTest {
        val store = LastDumpStore(preferences())
        store.save(dump)

        assertTrue(store.replace(dump, by = friendsDump))

        assertEquals(friendsDump, store.dump.first())
    }

    @Test
    fun `a dump of the same card read again is not replaced`() = runTest {
        val store = LastDumpStore(preferences())
        val readAgain = dump.copy(readAtEpochMillis = dump.readAtEpochMillis + 1_000)
        store.save(readAgain)

        assertFalse(store.replace(dump, by = friendsDump))
        assertFalse(store.replace(dump, by = null))

        assertEquals(readAgain, store.dump.first())
    }

    @Test
    fun `a dump stored at the moment of replacing the one before stays`() = runTest {
        val prefs = preferences()
        LastDumpStore(prefs).save(dump)
        val readMeanwhile = object : DataStore<Preferences> by prefs {
            override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences): Preferences {
                LastDumpStore(prefs).save(friendsDump)
                return prefs.updateData(transform)
            }
        }

        assertFalse(LastDumpStore(readMeanwhile).replace(dump, by = null))

        assertEquals(friendsDump, LastDumpStore(prefs).dump.first())
    }

    @Test
    fun `a damaged dump value is treated as no card and can be replaced`() = runTest {
        val prefs = preferences()
        prefs.edit { it[stringPreferencesKey("last_dump")] = "{ this is not json" }
        val store = LastDumpStore(prefs)

        assertNull(store.dump.first())
        store.save(dump)
        assertEquals(dump, store.dump.first())
    }

    @Test
    fun `a corrupt preferences file is replaced instead of failing every read`() = runTest {
        val path = tempFilePath("prefs.preferences_pb")
        FileSystem.SYSTEM.write(path) { writeUtf8("this is not a preferences file") }
        val store = LastDumpStore(preferences(path))

        assertNull(store.dump.first())
        store.save(dump)
        assertEquals(dump, store.dump.first())
    }

    @Test
    fun `settings default to auto detection and the brand colors`() = runTest {
        val repo = DataStoreSettingsRepository(preferences())
        assertEquals(AppSettings(), repo.settings.first())
    }

    @Test
    fun `settings are persisted`() = runTest {
        val repo = DataStoreSettingsRepository(preferences())
        repo.setSelection(ProfileSelection.Manual("ns"))
        repo.setThemeMode(ThemeMode.Dark)
        repo.setUseDynamicColor(true)
        assertEquals(AppSettings(ProfileSelection.Manual("ns"), ThemeMode.Dark, true), repo.settings.first())

        repo.setSelection(ProfileSelection.Auto)
        assertEquals(ProfileSelection.Auto, repo.settings.first().selection)
    }

    @Test
    fun `history and its reminder are off by default`() = runTest {
        val settings = DataStoreSettingsRepository(preferences()).settings.first()
        assertFalse(settings.isHistoryOn)
        assertFalse(settings.isHistoryReminderDue)
    }

    @Test
    fun `turning history on makes its reminder due and turning it off ends both`() = runTest {
        val repo = DataStoreSettingsRepository(preferences())
        repo.setHistoryOn(true)
        assertEquals(AppSettings(isHistoryOn = true, isHistoryReminderDue = true), repo.settings.first())

        repo.setHistoryOn(false)
        assertEquals(AppSettings(), repo.settings.first())
    }

    @Test
    fun `dismissing the history reminder leaves history on`() = runTest {
        val repo = DataStoreSettingsRepository(preferences())
        repo.setHistoryOn(true)
        repo.dismissHistoryReminder()
        assertEquals(AppSettings(isHistoryOn = true), repo.settings.first())

        repo.setHistoryOn(true)
        assertTrue(repo.settings.first().isHistoryReminderDue)
    }

    @Test
    fun `with full storage dismissing the history reminder leaves it due`() = runTest {
        val prefs = preferences()
        DataStoreSettingsRepository(prefs).setHistoryOn(true)
        val repo = DataStoreSettingsRepository(FullStorage(prefs.data))

        repo.dismissHistoryReminder()

        assertTrue(repo.settings.first().isHistoryReminderDue)
    }

    @Test
    fun `settings and the last dump share one file without disturbing each other`() = runTest {
        val prefs = preferences()
        val settings = DataStoreSettingsRepository(prefs)
        val store = LastDumpStore(prefs)

        settings.setThemeMode(ThemeMode.Light)
        store.save(dump)
        settings.setUseDynamicColor(true)

        assertEquals(dump, store.dump.first())
        assertEquals(AppSettings(themeMode = ThemeMode.Light, useDynamicColor = true), settings.settings.first())
    }

    @Test
    fun `selection codec tolerates garbage`() {
        assertEquals(ProfileSelection.Auto, decodeSelection(null))
        assertEquals(ProfileSelection.Auto, decodeSelection("manual:"))
        assertEquals(ProfileSelection.Auto, decodeSelection("whatever"))
        assertEquals(ProfileSelection.Manual("bg"), decodeSelection(encodeSelection(ProfileSelection.Manual("bg"))))
    }

    @Test
    fun `settings that cannot be written stay as they were`() = runTest {
        val repo = DataStoreSettingsRepository(FullStorage())
        repo.setSelection(ProfileSelection.Manual("ns"))
        repo.setThemeMode(ThemeMode.Dark)
        repo.setUseDynamicColor(true)
        repo.setHistoryOn(true)
        assertEquals(AppSettings(), repo.settings.first())
    }
}
