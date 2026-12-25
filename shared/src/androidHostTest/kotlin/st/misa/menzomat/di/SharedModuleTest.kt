package st.misa.menzomat.di

import androidx.lifecycle.viewModelScope
import androidx.room3.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.job
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.koin.core.Koin
import org.koin.dsl.koinApplication
import org.koin.dsl.module
import st.misa.menzomat.card.data.profile.studentcenter.StudentCenterLayout
import st.misa.menzomat.card.data.profile.studentcenter.currentCard
import st.misa.menzomat.card.data.profile.studentcenter.with
import st.misa.menzomat.card.domain.model.MealBalance
import st.misa.menzomat.card.domain.model.ScanEvent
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
import st.misa.menzomat.core.domain.desfire.CardDump
import st.misa.menzomat.fake.FakeDesfireCard
import st.misa.menzomat.fake.FakeNfcReader
import st.misa.menzomat.fake.FakeTag
import st.misa.menzomat.fake.canteenAid
import st.misa.menzomat.fake.tempFilePath
import st.misa.menzomat.history.data.local.HistoryDao
import st.misa.menzomat.history.data.local.HistoryDatabase
import st.misa.menzomat.history.domain.meals.mealHistory
import st.misa.menzomat.history.domain.repository.HistoryRepository
import st.misa.menzomat.history.domain.repository.SavedCardRepository
import st.misa.menzomat.history.presentation.HistoryViewModel
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.seconds

/** What each platform module has to provide, faked, so the shared wiring is checked without a device. */
@OptIn(ExperimentalCoroutinesApi::class)
class SharedModuleTest {
    private val fakePlatform = module {
        single<CoroutineDispatcher>(IO) { Dispatchers.Default }
        single { PreferencesPath(tempFilePath("wiring.preferences_pb").toString()) }
        single<NfcReader> { FakeNfcReader() }
        single {
            Room.inMemoryDatabaseBuilder<HistoryDatabase>().setDriver(BundledSQLiteDriver()).build().also { opened += it }
        }
    }
    private val opened = mutableListOf<HistoryDatabase>()

    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() {
        opened.forEach { it.close() }
        Dispatchers.resetMain()
    }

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
    fun `a card read with history on adds its meals to the saved student`() = runTest {
        val koin = koinApplication { modules(sharedModule, fakePlatform) }.koin
        val history = koin.get<HistoryRepository>()
        val balance = "1a0a 010500 1e1f1d 000000"
        val toppedUp = currentCard.with(2 to balance, 4 to "010a1a000000")
        val afterALunch = currentCard.with(2 to balance.replace("010500", "010400"), 3 to "e2030000", 4 to "0d0a1a000100")

        // The files and the database are real, so the waiting is too.
        withContext(Dispatchers.Default) {
            withTimeout(10.seconds) {
                koin.get<SavedCardRepository>().save(koin.read(toppedUp))
                history.setOn(true)
                val student = history.students.first { it.isNotEmpty() }.single()

                koin.read(afterALunch)

                val scans = history.history(student.id).first { it.scans.size == 2 }.scans
                val meals = mealHistory(scans, carriesOver = true, hasTenDayPeriods = false)?.records?.map { it.meals }
                assertEquals(listOf(MealBalance(breakfast = 0, lunch = 1, dinner = 0)), meals)
            }
        }
    }

    /** Holds a card with these [files] to the reader, and waits until it is read. */
    private suspend fun Koin.read(files: Map<Int, String?>): CardDump = coroutineScope {
        val reader = get<NfcReader>() as FakeNfcReader
        val completed = async { get<CardRepository>().scans.filterIsInstance<ScanEvent.Completed>().first() }
        reader.tagFlow.subscriptionCount.first { it > 0 }
        reader.tagFlow.emit(FakeTag.withCard(FakeDesfireCard(mapOf(canteenAid to files.mapValues { (id, hex) -> fakeFile(id, hex!!) }))))
        completed.await().dump
    }

    private fun fakeFile(id: Int, hex: String): FakeDesfireCard.FakeFile {
        val bytes = hex.replace(" ", "").hexToByteArray()
        return if (id == StudentCenterLayout.TRANSACTION_COUNTER) {
            FakeDesfireCard.FakeFile.Value(bytes.reversed().fold(0) { value, byte -> (value shl 8) or (byte.toInt() and 0xFF) }, readable = true)
        } else {
            FakeDesfireCard.FakeFile.Data(type = 1, bytes = bytes)
        }
    }

    @Test
    fun `the supported universities are registered`() {
        val koin = koinApplication { modules(sharedModule, fakePlatform) }.koin
        val ids = koin.get<List<CardProfile>>().map { it.id }
        assertEquals(listOf("ns", "bg"), ids)
        assertEquals(ids.toSet(), koin.get<ProfileRegistry>().all().map { it.id }.toSet())
    }
}
