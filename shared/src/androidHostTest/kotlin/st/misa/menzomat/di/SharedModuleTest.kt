package st.misa.menzomat.di

import androidx.lifecycle.viewModelScope
import androidx.room3.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.job
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.koin.dsl.koinApplication
import org.koin.dsl.module
import st.misa.menzomat.card.domain.nfc.NfcReader
import st.misa.menzomat.card.domain.profile.CardProfile
import st.misa.menzomat.card.domain.profile.ProfileRegistry
import st.misa.menzomat.card.domain.profile.ProfileResolver
import st.misa.menzomat.card.domain.profile.StoredCardDecoder
import st.misa.menzomat.card.domain.repository.CardReadListener
import st.misa.menzomat.card.domain.repository.CardRepository
import st.misa.menzomat.card.domain.repository.SettingsRepository
import st.misa.menzomat.card.presentation.card.CardViewModel
import st.misa.menzomat.card.presentation.settings.SettingsViewModel
import st.misa.menzomat.fake.FakeNfcReader
import st.misa.menzomat.fake.tempFilePath
import st.misa.menzomat.history.data.local.HistoryDao
import st.misa.menzomat.history.data.local.HistoryDatabase
import st.misa.menzomat.history.domain.repository.HistoryRepository
import st.misa.menzomat.history.domain.repository.SavedCardRepository
import st.misa.menzomat.history.presentation.HistoryViewModel
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals

/** What each platform module has to provide, faked, so the shared wiring is checked without a device. */
@OptIn(ExperimentalCoroutinesApi::class)
class SharedModuleTest {
    private val fakePlatform = module {
        single<CoroutineDispatcher>(IO) { Dispatchers.Default }
        single { PreferencesPath(tempFilePath("wiring.preferences_pb").toString()) }
        single<NfcReader> { FakeNfcReader() }
        single { Room.inMemoryDatabaseBuilder<HistoryDatabase>().setDriver(BundledSQLiteDriver()).build() }
    }

    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `everything the app asks for can be created`() = runTest {
        val koin = koinApplication { modules(sharedModule, fakePlatform) }.koin

        koin.get<CardRepository>()
        koin.get<SettingsRepository>()
        koin.get<ProfileRegistry>()
        koin.get<ProfileResolver>()
        koin.get<StoredCardDecoder>()
        koin.get<HistoryDao>()
        koin.get<CardReadListener>()
        koin.get<SavedCardRepository>()
        koin.get<HistoryRepository>()
        koin.get<CardViewModel>()
        koin.get<SettingsViewModel>()
        // It follows the last card from the start, which must not outlive the main dispatcher of this test.
        koin.get<HistoryViewModel>().viewModelScope.coroutineContext.job.cancelAndJoin()
    }

    @Test
    fun `the supported universities are registered`() {
        val koin = koinApplication { modules(sharedModule, fakePlatform) }.koin
        val ids = koin.get<List<CardProfile>>().map { it.id }
        assertEquals(listOf("ns", "bg"), ids)
        assertEquals(ids.toSet(), koin.get<ProfileRegistry>().all().map { it.id }.toSet())
    }
}
