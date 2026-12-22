package st.misa.menzomat.card.presentation.card

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import st.misa.menzomat.card.domain.model.AppSettings
import st.misa.menzomat.card.domain.model.CardReadError
import st.misa.menzomat.card.domain.model.Faculty
import st.misa.menzomat.card.domain.model.Institution
import st.misa.menzomat.card.domain.model.NfcStatus
import st.misa.menzomat.card.domain.model.ProfileSelection
import st.misa.menzomat.card.domain.model.ScanEvent
import st.misa.menzomat.card.domain.model.StudentCard
import st.misa.menzomat.card.domain.model.ThemeMode
import st.misa.menzomat.card.domain.nfc.NfcTag
import st.misa.menzomat.card.domain.profile.CardProfile
import st.misa.menzomat.card.domain.profile.ProfileRegistry
import st.misa.menzomat.card.domain.profile.ProfileResolver
import st.misa.menzomat.card.domain.repository.CardRepository
import st.misa.menzomat.card.domain.repository.SettingsRepository
import st.misa.menzomat.core.domain.desfire.Aid
import st.misa.menzomat.core.domain.desfire.AppDump
import st.misa.menzomat.core.domain.desfire.CardDump
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class CardViewModelTest {

    private class FakeRepository : CardRepository {
        override val nfcStatus: StateFlow<NfcStatus> = MutableStateFlow(NfcStatus.Ready)
        val scanEvents = MutableSharedFlow<ScanEvent>()
        override val scans: Flow<ScanEvent> = scanEvents
        val dump = MutableStateFlow<CardDump?>(null)
        override val lastDump: Flow<CardDump?> = dump
        override suspend fun readTapped(tag: NfcTag, onRecognized: () -> Unit) = Unit
        override suspend fun show(dump: CardDump) { this.dump.value = dump }
        override suspend fun clearLastDump() { dump.value = null }
    }

    private class FakeSettings : SettingsRepository {
        val state = MutableStateFlow(AppSettings())
        override val settings: Flow<AppSettings> = state
        override suspend fun setSelection(selection: ProfileSelection) = state.update { it.copy(selection = selection) }
        override suspend fun setThemeMode(mode: ThemeMode) = state.update { it.copy(themeMode = mode) }
        override suspend fun setUseDynamicColor(enabled: Boolean) = state.update { it.copy(useDynamicColor = enabled) }
        override suspend fun setHistoryOn(isOn: Boolean) =
            state.update { it.copy(isHistoryOn = isOn, isHistoryReminderDue = isOn) }
        override suspend fun dismissHistoryReminder() = state.update { it.copy(isHistoryReminderDue = false) }
    }

    private class StubProfile(
        override val id: String,
        private val score: Int,
        override val carriesMealsOver: Boolean = false,
        private val faculty: Faculty? = null,
    ) : CardProfile {
        override val displayName = "University $id"
        override val shortName = id.uppercase()
        override val applicationIds = emptySet<Aid>()
        override fun score(dump: CardDump) = score
        override fun decode(dump: CardDump) = StudentCard(
            cardNumber = "decoded-by-$id",
            institution = Institution(displayName, faculty),
        )
        override fun withoutNationalId(dump: CardDump) = dump
    }

    private val repository = FakeRepository()
    private val settings = FakeSettings()
    private val dump = CardDump("04AA", 0, listOf(AppDump(Aid(13))))

    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel(vararg profiles: CardProfile) =
        CardViewModel(repository, settings, ProfileResolver(ProfileRegistry(profiles.toList())))

    private fun kotlinx.coroutines.test.TestScope.states(vm: CardViewModel): List<CardUiState> {
        val seen = mutableListOf<CardUiState>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect { seen += it } }
        return seen
    }

    @Test
    fun `without a stored card the screen is empty but loaded`() = runTest {
        val seen = states(viewModel(StubProfile("ns", 100)))
        assertEquals(CardContent.Empty, seen.last().content)
        assertTrue(seen.last().isLoaded)
    }

    @Test
    fun `a stored card is decoded by the best profile`() = runTest {
        repository.dump.value = dump
        val seen = states(viewModel(StubProfile("ns", 100), StubProfile("bg", 40)))

        val content = assertIs<CardContent.Decoded>(seen.last().content)
        assertEquals("ns", content.profile.id)
        assertTrue(content.isAuto)
        assertEquals("decoded-by-ns", content.card.cardNumber)
        assertEquals(listOf("ns", "bg"), content.candidates.map { it.profile.id })
    }

    @Test
    fun `the decoded card says whether its profile carries meals over`() = runTest {
        repository.dump.value = dump
        val seen = states(viewModel(StubProfile("ns", 100, carriesMealsOver = true)))

        assertTrue(assertIs<CardContent.Decoded>(seen.last().content).carriesMealsOver)
    }

    @Test
    fun `switching profile re-decodes the stored card without a new read`() = runTest {
        repository.dump.value = dump
        val vm = viewModel(StubProfile("ns", 100), StubProfile("bg", 40))
        val seen = states(vm)

        vm.onSelectProfile(ProfileSelection.Manual("bg"))

        val content = assertIs<CardContent.Decoded>(seen.last().content)
        assertEquals("bg", content.profile.id)
        assertEquals(false, content.isAuto)
        assertEquals("decoded-by-bg", content.card.cardNumber)
        assertEquals(ProfileSelection.Manual("bg"), settings.state.value.selection)

        vm.onSelectProfile(ProfileSelection.Auto)
        assertEquals("ns", assertIs<CardContent.Decoded>(seen.last().content).profile.id)
    }

    @Test
    fun `a forced profile that another profile beats names the better match`() = runTest {
        repository.dump.value = dump
        val vm = viewModel(StubProfile("ns", 100), StubProfile("bg", 40))
        val seen = states(vm)

        vm.onSelectProfile(ProfileSelection.Manual("bg"))

        val match = assertIs<CardContent.Decoded>(seen.last().content).betterMatch
        assertEquals("ns", match?.profile?.id)
        assertEquals(100, match?.score)
    }

    @Test
    fun `automatic detection never suggests another profile`() = runTest {
        repository.dump.value = dump
        val seen = states(viewModel(StubProfile("ns", 100), StubProfile("bg", 40)))
        assertNull(assertIs<CardContent.Decoded>(seen.last().content).betterMatch)
    }

    @Test
    fun `a forced profile that is already the best match suggests nothing`() = runTest {
        repository.dump.value = dump
        val vm = viewModel(StubProfile("ns", 100), StubProfile("bg", 40))
        val seen = states(vm)
        vm.onSelectProfile(ProfileSelection.Manual("ns"))
        assertNull(assertIs<CardContent.Decoded>(seen.last().content).betterMatch)
    }

    @Test
    fun `a tie is not a better match`() = runTest {
        repository.dump.value = dump
        val vm = viewModel(StubProfile("ns", 100), StubProfile("bg", 100))
        val seen = states(vm)
        vm.onSelectProfile(ProfileSelection.Manual("bg"))
        assertNull(assertIs<CardContent.Decoded>(seen.last().content).betterMatch)
    }

    @Test
    fun `keeping the forced profile silences the suggestion for that card only`() = runTest {
        repository.dump.value = dump
        val vm = viewModel(StubProfile("ns", 100), StubProfile("bg", 40))
        val seen = states(vm)
        vm.onSelectProfile(ProfileSelection.Manual("bg"))
        assertIs<CardContent.Decoded>(seen.last().content).betterMatch ?: error("expected a suggestion")

        vm.onKeepProfile()
        assertNull(assertIs<CardContent.Decoded>(seen.last().content).betterMatch)

        repository.dump.value = CardDump("04BB", 0, listOf(AppDump(Aid(13))))
        assertEquals("ns", assertIs<CardContent.Decoded>(seen.last().content).betterMatch?.profile?.id)
    }

    @Test
    fun `deleting the data empties the screen`() = runTest {
        repository.dump.value = dump
        val vm = viewModel(StubProfile("ns", 100))
        val seen = states(vm)
        assertIs<CardContent.Decoded>(seen.last().content)

        vm.onDeleteData()

        assertEquals(CardContent.Empty, seen.last().content)
    }

    @Test
    fun `deleting the data also clears an old error`() = runTest {
        val vm = viewModel(StubProfile("ns", 100))
        val seen = states(vm)
        repository.scanEvents.subscriptionCount.first { it > 0 }
        repository.scanEvents.emit(ScanEvent.Failed(CardReadError.TagLost))
        assertEquals(CardReadError.TagLost, seen.last().error)

        vm.onDeleteData()

        assertNull(seen.last().error)
    }

    @Test
    fun `a card no profile recognizes keeps its raw dump`() = runTest {
        repository.dump.value = dump
        val seen = states(viewModel(StubProfile("ns", 0)))
        val content = assertIs<CardContent.Unrecognized>(seen.last().content)
        assertEquals(dump, content.dump)
    }

    @Test
    fun `reading and failure are reflected and can be dismissed`() = runTest {
        val vm = viewModel(StubProfile("ns", 100))
        val seen = states(vm)
        // Let the init collector subscribe before emitting.
        repository.scanEvents.subscriptionCount.first { it > 0 }

        repository.scanEvents.emit(ScanEvent.Started)
        assertTrue(seen.last().isReading)
        assertNull(seen.last().error)

        repository.scanEvents.emit(ScanEvent.Failed(CardReadError.TagLost))
        assertEquals(false, seen.last().isReading)
        assertEquals(CardReadError.TagLost, seen.last().error)

        vm.onDismissError()
        assertNull(seen.last().error)

        repository.scanEvents.emit(ScanEvent.Started)
        repository.scanEvents.emit(ScanEvent.Completed(dump))
        assertEquals(false, seen.last().isReading)
    }

    @Test
    fun `starting a new read clears the previous error`() = runTest {
        val vm = viewModel(StubProfile("ns", 100))
        val seen = states(vm)
        repository.scanEvents.subscriptionCount.first { it > 0 }

        repository.scanEvents.emit(ScanEvent.Failed(CardReadError.NotDesfire))
        assertEquals(CardReadError.NotDesfire, seen.last().error)
        repository.scanEvents.emit(ScanEvent.Started)
        assertNull(seen.last().error)
    }

    @Test
    fun `a completed read clears the error of one it overlapped`() = runTest {
        val seen = states(viewModel(StubProfile("ns", 100)))

        repository.scanEvents.emit(ScanEvent.Started)
        repository.scanEvents.emit(ScanEvent.Started)
        repository.scanEvents.emit(ScanEvent.Failed(CardReadError.TagLost))
        repository.scanEvents.emit(ScanEvent.Completed(dump))

        assertNull(seen.last().error)
    }

    @Test
    fun `sharing exports the raw dump as json`() = runTest {
        repository.dump.value = dump
        val vm = viewModel(StubProfile("ns", 100))
        states(vm)

        vm.onShareDump()
        val effect = assertIs<CardEffect.ShareText>(vm.effects.first())
        assertTrue("04AA" in effect.text, effect.text)
    }

    @Test
    fun `saving offers the raw dump as a named json file`() = runTest {
        repository.dump.value = dump
        val vm = viewModel(StubProfile("ns", 100))
        states(vm)

        vm.onSaveDump()
        val effect = assertIs<CardEffect.SaveText>(vm.effects.first())
        assertEquals(dumpFileName(dump), effect.fileName)
        assertTrue(effect.fileName.endsWith(".json"), effect.fileName)
        assertTrue("04AA" in effect.text, effect.text)
    }

    @Test
    fun `there is nothing to export before a card was read`() = runTest {
        val vm = viewModel(StubProfile("ns", 100))
        states(vm)
        vm.onCopyDump()
        vm.onSaveDump()
        vm.onOpenNfcSettings()
        assertEquals(CardEffect.OpenNfcSettings, vm.effects.first())
    }

    @Test
    fun `a faculty the profile does not know is unknown`() = runTest {
        repository.dump.value = dump
        val seen = states(viewModel(StubProfile("ns", 100, faculty = Faculty(7))))

        assertEquals(Faculty(7), assertIs<CardContent.Decoded>(seen.last().content).unknownFaculty)
    }

    @Test
    fun `a faculty the profile knows is not unknown`() = runTest {
        repository.dump.value = dump
        val seen = states(viewModel(StubProfile("ns", 100, faculty = Faculty(1, "ns-ftn"))))

        assertNull(assertIs<CardContent.Decoded>(seen.last().content).unknownFaculty)
    }

    @Test
    fun `a forced profile that fits worse does not call its faculty unknown`() = runTest {
        repository.dump.value = dump
        val vm = viewModel(StubProfile("ns", 100), StubProfile("bg", 50, faculty = Faculty(9)))
        val seen = states(vm)

        vm.onSelectProfile(ProfileSelection.Manual("bg"))
        vm.onKeepProfile()

        assertNull(assertIs<CardContent.Decoded>(seen.last().content).unknownFaculty)
    }

    @Test
    fun `reporting an unknown faculty names it and attaches the card`() = runTest {
        repository.dump.value = dump
        val vm = viewModel(StubProfile("ns", 100, faculty = Faculty(7)))
        states(vm)

        vm.onReportUnknownFaculty()
        val effect = assertIs<CardEffect.ReportUnknownFaculty>(vm.effects.first())
        assertEquals("University ns", effect.university)
        assertEquals(7, effect.facultyId)
        assertEquals(dumpFileName(dump), effect.attachment.fileName)
        assertEquals("application/json", effect.attachment.mimeType)
        assertTrue("04AA" in effect.attachment.text, effect.attachment.text)
    }
}
