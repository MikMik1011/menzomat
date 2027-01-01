package st.misa.menzomat.di

import androidx.room3.Room
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import org.koin.android.ext.koin.androidContext
import org.koin.dsl.bind
import org.koin.dsl.module
import st.misa.menzomat.card.data.nfc.AndroidNfcReader
import st.misa.menzomat.card.data.nfc.CardTapReader
import st.misa.menzomat.card.domain.nfc.NfcReader
import st.misa.menzomat.history.data.local.HistoryDatabase

/** What [sharedModule] needs from Android. */
val androidPlatformModule = module {
    single<CoroutineDispatcher>(IO) { Dispatchers.IO }
    single { PreferencesPath(androidContext().filesDir.resolve("menzomat.preferences_pb").absolutePath) }
    // Without a driver Room uses Android's own SQLite, so the app carries no native library for it.
    single { Room.databaseBuilder<HistoryDatabase>(androidContext(), "history.db").build() }
    single { AndroidNfcReader(androidContext()) } bind NfcReader::class
    single { CardTapReader(get(), get()) }
}
