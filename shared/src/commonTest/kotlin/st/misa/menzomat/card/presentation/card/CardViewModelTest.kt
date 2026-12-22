package st.misa.menzomat.card.presentation.card

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import st.misa.menzomat.card.domain.model.AppSettings
import st.misa.menzomat.card.domain.model.CardReadError
import st.misa.menzomat.card.domain.model.Faculty
import st.misa.menzomat.card.domain.model.Holder
import st.misa.menzomat.card.domain.model.Institution
import st.misa.menzomat.card.domain.model.NfcStatus
import st.misa.menzomat.card.domain.model.ProfileSelection
import st.misa.menzomat.card.domain.model.ScanEvent
import st.misa.menzomat.card.domain.model.StudentCard
import st.misa.menzomat.card.domain.model.StudyLevel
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
import st.misa.menzomat.fake.FakeSavedCardRepository
import st.misa.menzomat.history.domain.model.SavedStudent
import st.misa.menzomat.history.domain.model.StudentDetails
import st.misa.menzomat.history.domain.model.StudentKey
import st.misa.menzomat.history.domain.repository.CardStatus
import st.misa.menzomat.history.domain.repository.SavedCardRepository
import st.misa.menzomat.history.presentation.StudentOption
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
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
        private val holder: Holder? = null,
        private val studentId: String? = null,
    ) : CardProfile {
        override val displayName = "University $id"
        override val shortName = id.uppercase()
        override val applicationIds = emptySet<Aid>()
        override fun score(dump: CardDump) = score
        override fun decode(dump: CardDump) = StudentCard(
            holder = holder,
            cardNumber = "decoded-by-$id",
            institution = Institution(displayName, faculty, studentId = studentId),
        )
        override fun withoutNationalId(dump: CardDump) = dump
    }

    /** Storage that is slow to open: what is asked before [hasAnswered] waits for it. */
    private class SlowSavedCards(private val cardsOnceOpen: SavedCardRepository) : SavedCardRepository by cardsOnceOpen {
        val hasAnswered = MutableStateFlow(false)
        override val cards: Flow<List<SavedStudent>> = onceOpen { cardsOnceOpen.cards }
        override fun statusOf(dump: CardDump): Flow<CardStatus> = onceOpen { cardsOnceOpen.statusOf(dump) }

        private fun <T> onceOpen(source: () -> Flow<T>): Flow<T> = flow {
            hasAnswered.first { it }
            emitAll(source())
        }
    }

    private val repository = FakeRepository()
    private val settings = FakeSettings()
    private val savedCards = FakeSavedCardRepository()
    private val dump = CardDump("04AA", 0, listOf(AppDump(Aid(13))))
    private val friendsDump = CardDump("04BB", 1, listOf(AppDump(Aid(13))))
    private val thirdDump = CardDump("04CC", 2, listOf(AppDump(Aid(13))))
    private val own = student(1, "ANA", "1/23")
    private val friend = student(2, "MARKO", "2/23")
    private val third = student(3, "PERA", "3/23")

    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel(vararg profiles: CardProfile, savedCards: SavedCardRepository = this.savedCards): CardViewModel {
        val registry = ProfileRegistry(profiles.toList())
        return CardViewModel(repository, settings, ProfileResolver(registry), savedCards, registry)
    }

    private fun student(id: Long, firstName: String, index: String) = SavedStudent(
        id,
        StudentKey("ns", facultyId = 1, index),
        StudentDetails(firstName, "TEST", studyYear = 2, StudyLevel.Undergraduate),
    )

    /** Makes the three cards eligible, and saves the given ones. */
    private suspend fun save(vararg dumps: CardDump) {
        savedCards.owners += mapOf(dump.uid to own, friendsDump.uid to friend, thirdDump.uid to third)
        dumps.forEach { savedCards.save(it) }
    }

    private fun CardUiState.dumpOnScreen(): CardDump = assertIs<CardContent.Decoded>(content).dump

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

    @Test
    fun `a card that is not saved offers to be saved`() = runTest {
        save()
        repository.dump.value = dump
        val vm = viewModel(StubProfile("ns", 100))
        val seen = states(vm)
        assertEquals(SaveOffer.Notice, seen.last().saveOffer)
        assertFalse(seen.last().isHistoryOn)

        vm.onSaveCard()

        assertEquals(SaveOffer.None, seen.last().saveOffer)
        assertEquals(mapOf(own.id to dump), savedCards.copies.value)
    }

    @Test
    fun `a closed notice leaves the icon for that card only`() = runTest {
        save()
        repository.dump.value = dump
        val vm = viewModel(StubProfile("ns", 100))
        val seen = states(vm)

        vm.onDismissSaveNotice()
        assertEquals(SaveOffer.Icon, seen.last().saveOffer)
        assertEquals(emptyMap(), savedCards.copies.value)

        repository.dump.value = friendsDump
        assertEquals(SaveOffer.Notice, seen.last().saveOffer)

        repository.dump.value = dump
        assertEquals(SaveOffer.Icon, seen.last().saveOffer)
        vm.onSaveCard()
        assertEquals(SaveOffer.None, seen.last().saveOffer)
        assertEquals(mapOf(own.id to dump), savedCards.copies.value)
    }

    @Test
    fun `a card that is not eligible offers nothing`() = runTest {
        repository.dump.value = dump
        val seen = states(viewModel(StubProfile("ns", 100)))

        assertIs<CardContent.Decoded>(seen.last().content)
        assertEquals(SaveOffer.None, seen.last().saveOffer)
    }

    @Test
    fun `with history on the state says that meals are saved too`() = runTest {
        save()
        settings.setHistoryOn(true)
        repository.dump.value = dump
        val seen = states(viewModel(StubProfile("ns", 100)))

        assertEquals(SaveOffer.Notice, seen.last().saveOffer)
        assertTrue(seen.last().isHistoryOn)
    }

    @Test
    fun `a saved card can be opened after a friend was scanned`() = runTest {
        save(dump)
        repository.dump.value = friendsDump
        val vm = viewModel(StubProfile("ns", 100, holder = Holder("MARKO", "TEST"), studentId = "2/23"))
        val seen = states(vm)

        val friendsOption = StudentOption(StudentOption.UNSAVED, "Marko Test", "2/23", "University ns")
        val ownOption = StudentOption(own.id, "Ana Test", "1/23", "University ns")
        assertEquals(CardChoices(listOf(friendsOption, ownOption), StudentOption.UNSAVED), seen.last().cardChoices)

        vm.onOpenSavedCard(own.id)

        assertEquals(dump, seen.last().dumpOnScreen())
        assertEquals(SaveOffer.None, seen.last().saveOffer)
        assertEquals(CardChoices(), seen.last().cardChoices)
    }

    @Test
    fun `the card on screen comes first among the saved ones`() = runTest {
        save(dump, friendsDump, thirdDump)
        repository.dump.value = friendsDump
        val seen = states(viewModel(StubProfile("ns", 100)))

        assertEquals(friend.id, seen.last().cardChoices.shownId)
        assertEquals(listOf(friend.id, third.id, own.id), seen.last().cardChoices.options.map { it.id })
    }

    @Test
    fun `a card that is not eligible can still be left for a saved one`() = runTest {
        save(dump)
        repository.dump.value = CardDump("04DD", 3, listOf(AppDump(Aid(13))))
        val vm = viewModel(StubProfile("ns", 100))
        val seen = states(vm)
        assertEquals(listOf(StudentOption.UNSAVED, own.id), seen.last().cardChoices.options.map { it.id })

        vm.onOpenSavedCard(own.id)

        assertEquals(dump, seen.last().dumpOnScreen())
    }

    @Test
    fun `opening a saved card is not a scan`() = runTest {
        save(dump)
        repository.dump.value = friendsDump
        val vm = viewModel(StubProfile("ns", 100))
        val seen = states(vm)
        repository.scanEvents.subscriptionCount.first { it > 0 }
        repository.scanEvents.emit(ScanEvent.Failed(CardReadError.TagLost))
        assertEquals(CardReadError.TagLost, seen.last().error)

        vm.onOpenSavedCard(own.id)

        assertEquals(dump, seen.last().dumpOnScreen())
        assertNull(seen.last().error)
        assertEquals(mapOf(own.id to dump), savedCards.copies.value)
    }

    @Test
    fun `with only the shown card saved there is nothing to choose`() = runTest {
        save(dump)
        repository.dump.value = dump
        val seen = states(viewModel(StubProfile("ns", 100)))

        assertEquals(CardChoices(), seen.last().cardChoices)
    }

    @Test
    fun `deleting a card shows the saved card read last`() = runTest {
        save(dump, friendsDump, thirdDump)
        repository.dump.value = dump
        val vm = viewModel(StubProfile("ns", 100))
        val seen = states(vm)

        vm.onDeleteData()

        assertEquals(thirdDump, seen.last().dumpOnScreen())
        assertEquals(mapOf(friend.id to friendsDump, third.id to thirdDump), savedCards.copies.value)
    }

    @Test
    fun `a card being deleted does not ask to be saved`() = runTest {
        save(dump, friendsDump)
        repository.dump.value = dump
        val vm = viewModel(StubProfile("ns", 100))
        val seen = states(vm)

        vm.onDeleteData()

        assertEquals(friendsDump, seen.last().dumpOnScreen())
        assertTrue(seen.none { it.saveOffer != SaveOffer.None })
    }

    @Test
    fun `deleting a card that was never saved goes back to a saved one`() = runTest {
        save(dump)
        repository.dump.value = friendsDump
        val vm = viewModel(StubProfile("ns", 100))
        val seen = states(vm)

        vm.onDeleteData()

        assertEquals(dump, seen.last().dumpOnScreen())
        assertEquals(mapOf(own.id to dump), savedCards.copies.value)
    }

    @Test
    fun `deleting the last card leaves none on screen`() = runTest {
        save(dump)
        repository.dump.value = dump
        val vm = viewModel(StubProfile("ns", 100))
        val seen = states(vm)

        vm.onDeleteData()

        assertEquals(CardContent.Empty, seen.last().content)
        assertEquals(emptyMap(), savedCards.copies.value)
    }

    @Test
    fun `a damaged copy is passed over when a card is deleted`() = runTest {
        save(dump, friendsDump, thirdDump)
        savedCards.damaged += third.id
        repository.dump.value = dump
        val vm = viewModel(StubProfile("ns", 100))
        val seen = states(vm)

        vm.onDeleteData()

        assertEquals(friendsDump, seen.last().dumpOnScreen())
    }

    @Test
    fun `a card that is gone by the time it is picked changes nothing`() = runTest {
        save(dump)
        savedCards.damaged += own.id
        repository.dump.value = friendsDump
        val vm = viewModel(StubProfile("ns", 100))
        val seen = states(vm)
        val before = seen.last()

        vm.onOpenSavedCard(own.id)

        assertEquals(before, seen.last())
    }

    @Test
    fun `a card is shown while the saved cards do not answer`() = runTest {
        save(friendsDump)
        repository.dump.value = dump
        val seen = states(viewModel(StubProfile("ns", 100), savedCards = SlowSavedCards(savedCards)))

        assertTrue(seen.last().isLoaded)
        assertEquals(dump, seen.last().dumpOnScreen())
        assertEquals(SaveOffer.None, seen.last().saveOffer)
        assertEquals(CardChoices(), seen.last().cardChoices)
    }

    @Test
    fun `the offer and the choices follow once the saved cards answer`() = runTest {
        save(friendsDump)
        repository.dump.value = dump
        val slow = SlowSavedCards(savedCards)
        val seen = states(viewModel(StubProfile("ns", 100), savedCards = slow))
        assertEquals(dump, seen.last().dumpOnScreen())

        slow.hasAnswered.value = true

        assertEquals(SaveOffer.Notice, seen.last().saveOffer)
        assertEquals(listOf(StudentOption.UNSAVED, friend.id), seen.last().cardChoices.options.map { it.id })
    }

    @Test
    fun `a card that turns out to be saved never asks to be saved`() = runTest {
        save(dump)
        repository.dump.value = dump
        val slow = SlowSavedCards(savedCards)
        val seen = states(viewModel(StubProfile("ns", 100), savedCards = slow))
        assertEquals(dump, seen.last().dumpOnScreen())

        slow.hasAnswered.value = true
        // The next card is asked about anew, and must not take over what was known of this one.
        slow.hasAnswered.value = false
        repository.dump.value = friendsDump

        assertEquals(friendsDump, seen.last().dumpOnScreen())
        assertTrue(seen.all { it.saveOffer == SaveOffer.None && it.cardChoices == CardChoices() })
    }

    @Test
    fun `an unsaved card read again keeps its notice while the saved cards are asked`() = runTest {
        save()
        repository.dump.value = dump
        val slow = SlowSavedCards(savedCards).apply { hasAnswered.value = true }
        val seen = states(viewModel(StubProfile("ns", 100), savedCards = slow))
        assertEquals(SaveOffer.Notice, seen.last().saveOffer)

        slow.hasAnswered.value = false
        val readAgain = dump.copy(readAtEpochMillis = 5)
        repository.dump.value = readAgain

        assertEquals(readAgain, seen.last().dumpOnScreen())
        assertEquals(SaveOffer.Notice, seen.last().saveOffer)
    }
}
