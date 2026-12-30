package st.misa.menzomat.card.presentation.card

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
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
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalCoroutinesApi::class)
class CardViewModelTest {

    private class FakeRepository : CardRepository {
        override val nfcStatus: StateFlow<NfcStatus> = MutableStateFlow(NfcStatus.Ready)
        val scanEvents = MutableSharedFlow<ScanEvent>()
        override val scans: Flow<ScanEvent> = scanEvents
        val dump = MutableStateFlow<CardDump?>(null)
        override val lastDump: Flow<CardDump?> = dump
        override suspend fun readTapped(tag: NfcTag, onRecognized: () -> Unit) = Unit
        var isStorageFull = false
        override suspend fun replaceLastDump(shown: CardDump?, by: CardDump?): Boolean =
            !isStorageFull && dump.compareAndSet(shown, by)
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
        override val nextMonthOnSaleFrom: Int? = null,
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

        override suspend fun cardOf(studentId: Long): CardDump? {
            open()
            return cardsOnceOpen.cardOf(studentId)
        }

        override suspend fun deleteCard(dump: CardDump) {
            open()
            cardsOnceOpen.deleteCard(dump)
        }

        /** A thread that is stuck in the database does not notice that nobody waits for it any more. */
        private suspend fun open() = withContext(NonCancellable) { hasAnswered.first { it } }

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

    private fun TestScope.states(vm: CardViewModel): List<CardUiState> {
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
    fun `the decoded card says when its profile sells the next month`() = runTest {
        repository.dump.value = dump
        val seen = states(viewModel(StubProfile("bg", 100, nextMonthOnSaleFrom = 27)))

        assertEquals(27, assertIs<CardContent.Decoded>(seen.last().content).nextMonthOnSaleFrom)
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
    fun `deleting a card does not forget which other cards keep the profile`() = runTest {
        save(dump, friendsDump)
        repository.dump.value = dump
        val vm = viewModel(StubProfile("ns", 100), StubProfile("bg", 40))
        val seen = states(vm)
        vm.onSelectProfile(ProfileSelection.Manual("bg"))
        vm.onKeepProfile()
        repository.dump.value = friendsDump
        vm.onKeepProfile()

        vm.onDeleteData(friendsDump.uid)

        assertEquals(dump, seen.last().dumpOnScreen())
        assertNull(assertIs<CardContent.Decoded>(seen.last().content).betterMatch)
    }

    @Test
    fun `deleting the data empties the screen`() = runTest {
        repository.dump.value = dump
        val vm = viewModel(StubProfile("ns", 100))
        val seen = states(vm)
        assertIs<CardContent.Decoded>(seen.last().content)

        vm.onDeleteData(dump.uid)

        assertEquals(CardContent.Empty, seen.last().content)
    }

    @Test
    fun `deleting the data also clears an old error`() = runTest {
        repository.dump.value = dump
        val vm = viewModel(StubProfile("ns", 100))
        val seen = states(vm)
        repository.scanEvents.subscriptionCount.first { it > 0 }
        repository.scanEvents.emit(ScanEvent.Failed(CardReadError.TagLost))
        assertEquals(CardReadError.TagLost, seen.last().error)

        vm.onDeleteData(dump.uid)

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

    /** How many times a scan that ends with [events] asked for the card screen. */
    private suspend fun TestScope.cardScreenRequestsAfter(vararg events: ScanEvent): Int {
        val vm = viewModel(StubProfile("ns", 100))
        var requests = 0
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.needsCardScreen.collect { requests++ } }
        repository.scanEvents.subscriptionCount.first { it > 0 }
        repository.scanEvents.emit(ScanEvent.Started)
        assertEquals(0, requests, "a scan that has only started")
        events.forEach { repository.scanEvents.emit(it) }
        return requests
    }

    @Test
    fun `a scan of a saved card needs the card screen only while history is off`() = runTest {
        save(dump)

        assertEquals(1, cardScreenRequestsAfter(ScanEvent.Completed(dump)))
        settings.setHistoryOn(true)
        assertEquals(0, cardScreenRequestsAfter(ScanEvent.Completed(dump)))
    }

    @Test
    fun `a card that is not saved needs the card screen always`() = runTest {
        save()

        assertEquals(1, cardScreenRequestsAfter(ScanEvent.Completed(dump)))
        settings.setHistoryOn(true)
        assertEquals(1, cardScreenRequestsAfter(ScanEvent.Completed(dump)))
    }

    @Test
    fun `a card that is not eligible needs the card screen always`() = runTest {
        assertEquals(1, cardScreenRequestsAfter(ScanEvent.Completed(dump)))
        settings.setHistoryOn(true)
        assertEquals(1, cardScreenRequestsAfter(ScanEvent.Completed(dump)))
    }

    @Test
    fun `a card that is not read needs the card screen always`() = runTest {
        assertEquals(1, cardScreenRequestsAfter(ScanEvent.Failed(CardReadError.TagLost)))
        settings.setHistoryOn(true)
        assertEquals(1, cardScreenRequestsAfter(ScanEvent.Failed(CardReadError.TagLost)))
    }

    @Test
    fun `opening a saved card does not need the card screen`() = runTest {
        save(dump)
        repository.dump.value = friendsDump
        val vm = viewModel(StubProfile("ns", 100))
        val seen = states(vm)
        var requests = 0
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.needsCardScreen.collect { requests++ } }

        vm.onOpenSavedCard(own.id)

        assertEquals(dump, seen.last().dumpOnScreen())
        assertEquals(0, requests)
    }

    @Test
    fun `a late answer about a card does not matter once the next one is read`() = runTest {
        save(friendsDump)
        settings.setHistoryOn(true)
        val slow = SlowSavedCards(savedCards)
        val vm = viewModel(StubProfile("ns", 100), savedCards = slow)
        var requests = 0
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.needsCardScreen.collect { requests++ } }
        repository.scanEvents.subscriptionCount.first { it > 0 }
        repository.scanEvents.emit(ScanEvent.Started)
        repository.scanEvents.emit(ScanEvent.Completed(dump))
        repository.scanEvents.emit(ScanEvent.Started)
        repository.scanEvents.emit(ScanEvent.Completed(friendsDump))

        slow.hasAnswered.value = true

        assertEquals(0, requests)
    }

    @Test
    fun `a scan needs the card screen when the saved cards never answer`() = runTest {
        save(dump)
        settings.setHistoryOn(true)
        val vm = viewModel(StubProfile("ns", 100), savedCards = SlowSavedCards(savedCards))
        var requests = 0
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.needsCardScreen.collect { requests++ } }
        repository.scanEvents.subscriptionCount.first { it > 0 }

        repository.scanEvents.emit(ScanEvent.Started)
        repository.scanEvents.emit(ScanEvent.Completed(dump))
        advanceUntilIdle()

        assertEquals(1, requests)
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
        assertEquals("ns", effect.profile.id)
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

        vm.onSaveCard(dump.uid)

        assertEquals(SaveOffer.None, seen.last().saveOffer)
        assertEquals(mapOf(own.id to dump), savedCards.copies.value)
    }

    @Test
    fun `only the card on screen can be saved`() = runTest {
        save()
        repository.dump.value = friendsDump
        val vm = viewModel(StubProfile("ns", 100))
        states(vm)

        vm.onSaveCard(dump.uid)

        assertEquals(emptyMap(), savedCards.copies.value)
    }

    @Test
    fun `a closed notice leaves the icon for that card only`() = runTest {
        save()
        repository.dump.value = dump
        val vm = viewModel(StubProfile("ns", 100))
        val seen = states(vm)

        vm.onDismissSaveNotice(dump.uid)
        assertEquals(SaveOffer.Icon, seen.last().saveOffer)
        assertEquals(emptyMap(), savedCards.copies.value)

        repository.dump.value = friendsDump
        assertEquals(SaveOffer.Notice, seen.last().saveOffer)

        repository.dump.value = dump
        assertEquals(SaveOffer.Icon, seen.last().saveOffer)
        vm.onSaveCard(dump.uid)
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
        val vm = viewModel(StubProfile("ns", 100, holder = Holder("MARKO", "TEST"), studentId = "2/23", faculty = Faculty(2)))
        val seen = states(vm)

        val ns = ProfileInfo("ns", "University ns", "NS")
        val friendsOption = StudentOption(StudentOption.UNSAVED, "Marko Test", Faculty(2), "2/23", ns)
        val ownOption = StudentOption(own.id, "Ana Test", Faculty(1), "1/23", ns)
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
    fun `a card no profile recognizes can be left for a saved one`() = runTest {
        save(dump)
        val unknown = CardDump("04DD", 3, listOf(AppDump(Aid(99))))
        repository.dump.value = unknown
        val onlyThirteen = object : CardProfile by StubProfile("ns", 100) {
            override fun score(dump: CardDump) = if (dump.uid == unknown.uid) 0 else 100
        }
        val vm = viewModel(onlyThirteen)
        val seen = states(vm)
        assertIs<CardContent.Unrecognized>(seen.last().content)
        val unknownOption = StudentOption(StudentOption.UNSAVED, name = null, faculty = null, index = "", city = null)
        assertEquals(unknownOption, seen.last().cardChoices.options.first())
        assertEquals(listOf(StudentOption.UNSAVED, own.id), seen.last().cardChoices.options.map { it.id })

        vm.onOpenSavedCard(own.id)

        assertEquals(dump, seen.last().dumpOnScreen())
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

        vm.onDeleteData(dump.uid)

        assertEquals(thirdDump, seen.last().dumpOnScreen())
        assertEquals(mapOf(friend.id to friendsDump, third.id to thirdDump), savedCards.copies.value)
    }

    @Test
    fun `a card being deleted does not ask to be saved`() = runTest {
        save(dump, friendsDump)
        repository.dump.value = dump
        val vm = viewModel(StubProfile("ns", 100))
        val seen = states(vm)

        vm.onDeleteData(dump.uid)

        assertEquals(friendsDump, seen.last().dumpOnScreen())
        assertTrue(seen.none { it.saveOffer != SaveOffer.None })
    }

    @Test
    fun `deleting a card that was never saved goes back to a saved one`() = runTest {
        save(dump)
        repository.dump.value = friendsDump
        val vm = viewModel(StubProfile("ns", 100))
        val seen = states(vm)

        vm.onDeleteData(friendsDump.uid)

        assertEquals(dump, seen.last().dumpOnScreen())
        assertEquals(mapOf(own.id to dump), savedCards.copies.value)
    }

    @Test
    fun `deleting the last card leaves none on screen`() = runTest {
        save(dump)
        repository.dump.value = dump
        val vm = viewModel(StubProfile("ns", 100))
        val seen = states(vm)

        vm.onDeleteData(dump.uid)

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

        vm.onDeleteData(dump.uid)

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

        assertEquals(dump, seen.last().dumpOnScreen())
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

    @Test
    fun `what is known of one card is not said of the next`() = runTest {
        save(thirdDump)
        repository.dump.value = dump
        val slow = SlowSavedCards(savedCards).apply { hasAnswered.value = true }
        val seen = states(viewModel(StubProfile("ns", 100), savedCards = slow))
        assertEquals(SaveOffer.Notice, seen.last().saveOffer)
        assertEquals(2, seen.last().cardChoices.options.size)

        slow.hasAnswered.value = false
        repository.dump.value = friendsDump

        assertEquals(friendsDump, seen.last().dumpOnScreen())
        assertEquals(SaveOffer.None, seen.last().saveOffer)
        assertEquals(CardChoices(), seen.last().cardChoices)
    }

    @Test
    fun `coming back to the app keeps the offer and the choices while the saved cards are asked again`() = runTest {
        save(friendsDump)
        repository.dump.value = dump
        val slow = SlowSavedCards(savedCards).apply { hasAnswered.value = true }
        val vm = viewModel(StubProfile("ns", 100), savedCards = slow)
        val before = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
        val choices = vm.uiState.value.cardChoices
        assertEquals(2, choices.options.size)

        before.cancel()
        advanceTimeBy(1.minutes)
        slow.hasAnswered.value = false
        val seen = states(vm)
        // Something that makes a new state, so that not only the last one from before is looked at.
        settings.setHistoryOn(true)

        assertTrue(seen.last().isHistoryOn)
        assertTrue(seen.all { it.saveOffer == SaveOffer.Notice && it.cardChoices == choices })
    }

    @Test
    fun `a card saved a moment ago is not another one to go to`() = runTest {
        save(dump)
        repository.dump.value = dump
        // The list and the status are two questions, and here the list was answered first.
        val halfway = object : SavedCardRepository by savedCards {
            override fun statusOf(dump: CardDump): Flow<CardStatus> =
                flowOf(CardStatus.NotSaved(own.key, own.details, isNoticeDismissed = false))
        }
        val seen = states(viewModel(StubProfile("ns", 100), savedCards = halfway))
        assertEquals(CardChoices(), seen.last().cardChoices)

        save(friendsDump)

        assertEquals(listOf(StudentOption.UNSAVED, friend.id), seen.last().cardChoices.options.map { it.id })
    }

    @Test
    fun `only the card that was asked about is deleted`() = runTest {
        save(dump, friendsDump)
        repository.dump.value = friendsDump
        val vm = viewModel(StubProfile("ns", 100))
        val seen = states(vm)

        vm.onDeleteData(dump.uid)

        assertEquals(friendsDump, seen.last().dumpOnScreen())
        assertEquals(mapOf(own.id to dump, friend.id to friendsDump), savedCards.copies.value)
    }

    @Test
    fun `a delete that never ends still lets another saved card take the place`() = runTest {
        save(dump, friendsDump, thirdDump)
        repository.dump.value = thirdDump
        // As after a write that hangs: it keeps every later one waiting, while reading goes on.
        val stuck = object : SavedCardRepository by savedCards {
            override suspend fun deleteCard(dump: CardDump) = withContext(NonCancellable) { awaitCancellation() }
        }
        val vm = viewModel(StubProfile("ns", 100), savedCards = stuck)
        val seen = states(vm)

        vm.onDeleteData(thirdDump.uid)
        advanceUntilIdle()

        assertEquals(friendsDump, seen.last().dumpOnScreen())
    }

    @Test
    fun `a card is deleted from the screen when the saved cards never answer`() = runTest {
        save(dump, friendsDump)
        repository.dump.value = dump
        val vm = viewModel(StubProfile("ns", 100), savedCards = SlowSavedCards(savedCards))
        val seen = states(vm)

        vm.onDeleteData(dump.uid)
        advanceUntilIdle()

        assertEquals(CardContent.Empty, seen.last().content)
    }

    @Test
    fun `a copy is deleted also when the saved cards answer after the wait`() = runTest {
        save(dump, friendsDump)
        repository.dump.value = dump
        val slow = SlowSavedCards(savedCards)
        val vm = viewModel(StubProfile("ns", 100), savedCards = slow)
        val seen = states(vm)
        vm.onDeleteData(dump.uid)
        advanceUntilIdle()

        slow.hasAnswered.value = true
        advanceUntilIdle()

        assertEquals(mapOf(friend.id to friendsDump), savedCards.copies.value)
        assertEquals(CardContent.Empty, seen.last().content)
    }

    @Test
    fun `a card read while another is being deleted stays on screen`() = runTest {
        save(dump, friendsDump)
        repository.dump.value = dump
        val slow = SlowSavedCards(savedCards)
        val vm = viewModel(StubProfile("ns", 100), savedCards = slow)
        val seen = states(vm)

        vm.onDeleteData(dump.uid)
        repository.dump.value = thirdDump
        slow.hasAnswered.value = true
        advanceUntilIdle()

        assertEquals(thirdDump, seen.last().dumpOnScreen())
        assertEquals(mapOf(friend.id to friendsDump), savedCards.copies.value)
    }

    @Test
    fun `the same card read again while it is being deleted stays on screen`() = runTest {
        save(dump, friendsDump)
        repository.dump.value = dump
        val slow = SlowSavedCards(savedCards)
        val vm = viewModel(StubProfile("ns", 100), savedCards = slow)
        val seen = states(vm)

        vm.onDeleteData(dump.uid)
        val readAgain = dump.copy(readAtEpochMillis = 9)
        repository.dump.value = readAgain
        slow.hasAnswered.value = true
        advanceUntilIdle()

        assertEquals(readAgain, seen.last().dumpOnScreen())
    }

    @Test
    fun `an older delete does not make the card of a newer one ask to be saved`() = runTest {
        save(friendsDump)
        repository.dump.value = dump
        val stuck = object : SavedCardRepository by savedCards {
            override suspend fun deleteCard(dump: CardDump) = withContext(NonCancellable) { awaitCancellation() }
        }
        val vm = viewModel(StubProfile("ns", 100), savedCards = stuck)
        val seen = states(vm)
        vm.onDeleteData(dump.uid)
        advanceTimeBy(1.seconds)
        repository.dump.value = thirdDump
        assertEquals(SaveOffer.Notice, seen.last().saveOffer)
        vm.onDeleteData(thirdDump.uid)

        // The first one gives up now, the second one a second later.
        advanceTimeBy(1.5.seconds)

        assertEquals(thirdDump, seen.last().dumpOnScreen())
        assertEquals(SaveOffer.None, seen.last().saveOffer)
        advanceUntilIdle()
        assertEquals(friendsDump, seen.last().dumpOnScreen())
    }

    @Test
    fun `a card read while the delete is given up on stays on screen`() = runTest {
        save(dump)
        repository.dump.value = dump
        val vm = viewModel(StubProfile("ns", 100), savedCards = SlowSavedCards(savedCards))
        val seen = states(vm)

        vm.onDeleteData(dump.uid)
        repository.dump.value = thirdDump
        advanceUntilIdle()

        assertEquals(thirdDump, seen.last().dumpOnScreen())
    }

    @Test
    fun `a card read while a saved one is being opened stays on screen`() = runTest {
        save(dump)
        repository.dump.value = friendsDump
        val slow = SlowSavedCards(savedCards)
        val vm = viewModel(StubProfile("ns", 100), savedCards = slow)
        val seen = states(vm)

        vm.onOpenSavedCard(own.id)
        repository.dump.value = thirdDump
        slow.hasAnswered.value = true
        advanceUntilIdle()

        assertEquals(thirdDump, seen.last().dumpOnScreen())
    }

    @Test
    fun `a saved card that takes too long does not open later`() = runTest {
        save(dump)
        repository.dump.value = friendsDump
        val slow = SlowSavedCards(savedCards)
        val vm = viewModel(StubProfile("ns", 100), savedCards = slow)
        val seen = states(vm)

        vm.onOpenSavedCard(own.id)
        advanceUntilIdle()
        slow.hasAnswered.value = true
        advanceUntilIdle()

        assertEquals(friendsDump, seen.last().dumpOnScreen())
    }

    @Test
    fun `the saved card picked last is the one that opens`() = runTest {
        save(dump, thirdDump)
        repository.dump.value = friendsDump
        val slow = SlowSavedCards(savedCards)
        val vm = viewModel(StubProfile("ns", 100), savedCards = slow)
        val seen = states(vm)

        vm.onOpenSavedCard(own.id)
        vm.onOpenSavedCard(third.id)
        slow.hasAnswered.value = true
        advanceUntilIdle()

        assertEquals(thirdDump, seen.last().dumpOnScreen())
    }

    @Test
    fun `picking a saved card does not stop a delete`() = runTest {
        save(friendsDump, thirdDump)
        repository.dump.value = dump
        val slow = SlowSavedCards(savedCards)
        val vm = viewModel(StubProfile("ns", 100), savedCards = slow)
        val seen = states(vm)

        vm.onOpenSavedCard(friend.id)
        vm.onDeleteData(dump.uid)
        vm.onOpenSavedCard(friend.id)
        slow.hasAnswered.value = true
        advanceUntilIdle()

        assertEquals(thirdDump, seen.last().dumpOnScreen())
    }

    @Test
    fun `with full storage opening a saved card leaves the one on screen`() = runTest {
        save(dump)
        repository.dump.value = friendsDump
        repository.isStorageFull = true
        val vm = viewModel(StubProfile("ns", 100))
        val seen = states(vm)

        vm.onOpenSavedCard(own.id)

        assertEquals(friendsDump, seen.last().dumpOnScreen())
    }

    @Test
    fun `with full storage a card that cannot be deleted can be saved again`() = runTest {
        save(dump, friendsDump)
        repository.dump.value = dump
        repository.isStorageFull = true
        val vm = viewModel(StubProfile("ns", 100))
        val seen = states(vm)

        // First another saved card would take its place, then none is left to.
        vm.onDeleteData(dump.uid)
        assertEquals(dump, seen.last().dumpOnScreen())
        assertEquals(SaveOffer.Notice, seen.last().saveOffer)

        savedCards.deleteCard(friendsDump)
        vm.onDeleteData(dump.uid)
        assertEquals(dump, seen.last().dumpOnScreen())
        assertEquals(SaveOffer.Notice, seen.last().saveOffer)
    }

    @Test
    fun `a card whose copy cannot be deleted does not take its own place`() = runTest {
        save(dump, friendsDump, thirdDump)
        repository.dump.value = thirdDump
        val stubborn = object : SavedCardRepository by savedCards {
            override suspend fun deleteCard(dump: CardDump) = Unit
        }
        val vm = viewModel(StubProfile("ns", 100), savedCards = stubborn)
        val seen = states(vm)

        vm.onDeleteData(thirdDump.uid)

        assertEquals(friendsDump, seen.last().dumpOnScreen())
    }

    @Test
    fun `a card that was not read whole does not bring its own copy back when deleted`() = runTest {
        save(dump, friendsDump)
        val notWhole = friendsDump.copy(readAtEpochMillis = 9)
        savedCards.notEligible += notWhole
        repository.dump.value = notWhole
        val stubborn = object : SavedCardRepository by savedCards {
            override suspend fun deleteCard(dump: CardDump) = Unit
        }
        val vm = viewModel(StubProfile("ns", 100), savedCards = stubborn)
        val seen = states(vm)

        vm.onDeleteData(notWhole.uid)

        assertEquals(dump, seen.last().dumpOnScreen())
    }
}
