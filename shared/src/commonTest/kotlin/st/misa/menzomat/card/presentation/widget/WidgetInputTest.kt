package st.misa.menzomat.card.presentation.widget

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import st.misa.menzomat.card.domain.model.StudyLevel
import st.misa.menzomat.card.domain.model.ThemeMode
import st.misa.menzomat.card.domain.profile.ProfileRegistry
import st.misa.menzomat.card.domain.profile.ProfileResolver
import st.misa.menzomat.core.domain.desfire.Aid
import st.misa.menzomat.core.domain.desfire.AppDump
import st.misa.menzomat.core.domain.desfire.CardDump
import st.misa.menzomat.fake.FakeCardRepository
import st.misa.menzomat.fake.FakeSavedCardRepository
import st.misa.menzomat.fake.FakeSettingsRepository
import st.misa.menzomat.fake.StubProfile
import st.misa.menzomat.history.domain.model.SavedStudent
import st.misa.menzomat.history.domain.model.StudentDetails
import st.misa.menzomat.history.domain.model.StudentKey
import st.misa.menzomat.history.domain.repository.CardStatus
import st.misa.menzomat.history.domain.repository.SavedCardRepository
import kotlin.test.Test
import kotlin.test.assertEquals

class WidgetInputTest {
    private val repository = FakeCardRepository()
    private val savedCards = FakeSavedCardRepository().apply {
        owners["04AA"] = student(id = 1)
        owners["04BB"] = student(id = 2)
    }
    private val settings = FakeSettingsRepository()
    private val resolver = ProfileResolver(ProfileRegistry(listOf(StubProfile("a", 80))))

    private val own = card("04AA", readAt = 1_000)
    private val friends = card("04BB", readAt = 2_000)

    private fun student(id: Long) = SavedStudent(id, StudentKey("a", 1, "$id/22"), StudentDetails(null, null, null, StudyLevel.Undergraduate))

    private fun card(uid: String, readAt: Long) = CardDump(uid, readAt, listOf(AppDump(Aid(13))))

    /** What the app does with a card held to the phone: it is the last one read, and the new copy of a student who is saved. */
    private suspend fun read(card: CardDump) {
        repository.show(card)
        if (savedCards.statusOf(card).first() is CardStatus.Saved) savedCards.save(card)
    }

    private fun inputs(savedCards: SavedCardRepository = this.savedCards) = widgetInputs(repository, savedCards, settings, resolver)

    /** The saved cards of a database that takes until [isOpen] to open. */
    private fun savedCardsOnce(isOpen: Flow<Boolean>) = object : SavedCardRepository by savedCards {
        override val lastRead = flow { isOpen.first { it }; emitAll(savedCards.lastRead) }
    }

    /** Everything the widget is drawn from, from now on. */
    private fun TestScope.widget(inputs: Flow<WidgetInput> = inputs()): List<WidgetInput> {
        val seen = mutableListOf<WidgetInput>()
        inputs.onEach { seen += it }.launchIn(backgroundScope)
        testScheduler.runCurrent()
        return seen
    }

    private val List<WidgetInput>.cards: List<CardDump?> get() = map { it.stored.decoded?.dump }

    @Test
    fun `the widget is redrawn when the card the theme or wallpaper colors change`() = runTest {
        val seen = widget()
        repository.show(own)
        testScheduler.runCurrent()
        settings.setThemeMode(ThemeMode.Dark)
        testScheduler.runCurrent()
        settings.setUseDynamicColor(true)
        testScheduler.runCurrent()

        assertEquals(4, seen.size)
        assertEquals(ThemeMode.Dark, seen.last().themeMode)
        assertEquals(true, seen.last().useDynamicColor)
    }

    @Test
    fun `the same card stored again does not redraw the widget`() = runTest {
        repository.show(own)
        val seen = widget()
        repository.storeAgain()
        testScheduler.runCurrent()
        settings.writeAgain()
        testScheduler.runCurrent()

        assertEquals(1, seen.size)
    }

    @Test
    fun `a card that is not saved does not take the place of a saved one`() = runTest {
        read(own)
        savedCards.save(own)
        val seen = widget()
        read(friends)
        testScheduler.runCurrent()
        assertEquals(listOf<CardDump?>(own), seen.cards)

        savedCards.save(friends)
        testScheduler.runCurrent()
        assertEquals(listOf<CardDump?>(own, friends), seen.cards)
    }

    @Test
    fun `the widget goes to the saved card that is read and not to one that is opened`() = runTest {
        savedCards.save(own)
        read(friends)
        savedCards.save(friends)
        val seen = widget()
        repository.replaceLastDump(friends, by = own)
        testScheduler.runCurrent()
        assertEquals(listOf<CardDump?>(friends), seen.cards)

        val ownAgain = card("04AA", readAt = 3_000)
        read(ownAgain)
        testScheduler.runCurrent()
        assertEquals(listOf<CardDump?>(friends, ownAgain), seen.cards)
    }

    @Test
    fun `while no card is saved the widget shows the last one read`() = runTest {
        val seen = widget()
        read(own)
        testScheduler.runCurrent()
        read(friends)
        testScheduler.runCurrent()

        assertEquals(listOf(null, own, friends), seen.cards)
    }

    /** The last card read may be one that is not saved, and must not show for a moment while the database opens. */
    @Test
    fun `the widget waits for the saved cards to answer`() = runTest {
        savedCards.save(own)
        repository.show(friends)
        val isOpen = MutableStateFlow(false)
        val seen = widget(inputs(savedCardsOnce(isOpen)))
        assertEquals(emptyList(), seen.cards)

        isOpen.value = true
        testScheduler.runCurrent()
        assertEquals(listOf<CardDump?>(own), seen.cards)
    }

    @Test
    fun `placed widgets already show the card read before the app started`() = runTest {
        savedCards.save(own)
        val seen = widget(inputs().notShownYet(startedAtEpochMillis = 2_500))
        assertEquals(emptyList(), seen.cards)

        val ownAgain = card("04AA", readAt = 3_000)
        read(ownAgain)
        testScheduler.runCurrent()
        assertEquals(listOf<CardDump?>(ownAgain), seen.cards)
    }

    /** A tapped card starts the app, and can be read before the database is open. */
    @Test
    fun `placed widgets do not show a card yet that was read while the app started`() = runTest {
        savedCards.save(own)
        val isOpen = MutableStateFlow(false)
        val seen = widget(inputs(savedCardsOnce(isOpen)).notShownYet(startedAtEpochMillis = 2_500))
        val ownAgain = card("04AA", readAt = 3_000)
        read(ownAgain)
        isOpen.value = true
        testScheduler.runCurrent()

        assertEquals(listOf<CardDump?>(ownAgain), seen.cards)
    }

    @Test
    fun `placed widgets without a card are drawn once one is read`() = runTest {
        val seen = widget(inputs().notShownYet(startedAtEpochMillis = 2_500))
        assertEquals(emptyList(), seen.cards)

        read(card("04AA", readAt = 3_000))
        testScheduler.runCurrent()
        assertEquals(1, seen.size)
    }

    @Test
    fun `a deleted card leaves the widget to the saved one read before it`() = runTest {
        savedCards.save(own)
        read(friends)
        savedCards.save(friends)
        val seen = widget()
        savedCards.deleteCard(friends)
        repository.replaceLastDump(friends, by = own)
        testScheduler.runCurrent()
        savedCards.deleteCard(own)
        repository.replaceLastDump(own, by = null)
        testScheduler.runCurrent()

        assertEquals(listOf(friends, own, null), seen.cards)
    }
}
