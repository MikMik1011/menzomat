package st.misa.menzomat.fake

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import okio.IOException

/** Preferences on a phone with no space left: they read as [data], empty unless given, and every write fails. */
class FullStorage(override val data: Flow<Preferences> = flowOf(emptyPreferences())) : DataStore<Preferences> {
    override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences): Preferences =
        throw IOException("No space left on device")
}
