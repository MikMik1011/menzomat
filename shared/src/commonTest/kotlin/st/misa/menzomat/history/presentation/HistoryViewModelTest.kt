package st.misa.menzomat.history.presentation

import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.datetime.YearMonth
import kotlinx.datetime.atTime
import kotlinx.datetime.toInstant
import st.misa.menzomat.card.domain.model.AppSettings
import st.misa.menzomat.card.domain.model.Faculty
import st.misa.menzomat.card.domain.model.Meal
import st.misa.menzomat.card.domain.model.MealBalance
import st.misa.menzomat.card.domain.model.ScanEvent
import st.misa.menzomat.card.domain.model.StudyLevel
import st.misa.menzomat.card.domain.profile.ProfileRegistry
import st.misa.menzomat.card.domain.repository.CardRepository
import st.misa.menzomat.card.presentation.card.ProfileInfo
import st.misa.menzomat.core.domain.desfire.CardDump
import st.misa.menzomat.fake.FakeCardRepository
import st.misa.menzomat.fake.FakeHistoryRepository
import st.misa.menzomat.fake.FakeHistoryRepository.History
import st.misa.menzomat.fake.FakeSavedCardRepository
import st.misa.menzomat.fake.FakeSettingsRepository
import st.misa.menzomat.fake.StubProfile
import st.misa.menzomat.history.domain.meals.CARD_TIME_ZONE
import st.misa.menzomat.history.domain.meals.CalendarDay
import st.misa.menzomat.history.domain.meals.MealStreak
import st.misa.menzomat.history.domain.meals.MonthSummary
import st.misa.menzomat.history.domain.meals.StreakDays
import st.misa.menzomat.history.domain.meals.YearSummary
import st.misa.menzomat.history.domain.model.DayMeal
import st.misa.menzomat.history.domain.model.MealNote
import st.misa.menzomat.history.domain.model.MonthAnswer
import st.misa.menzomat.history.domain.model.SavedHistory
import st.misa.menzomat.history.domain.model.SavedScan
import st.misa.menzomat.history.domain.model.SavedStudent
import st.misa.menzomat.history.domain.model.ScanNumbers
import st.misa.menzomat.history.domain.model.StudentDetails
import st.misa.menzomat.history.domain.model.StudentKey
import st.misa.menzomat.history.domain.model.UndatedAnswer
import st.misa.menzomat.history.domain.repository.HistoryRepository
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalCoroutinesApi::class)
class HistoryViewModelTest {
    private val ana = student(1, "ns", "ANA", "ANIĆ")
    private val petar = student(2, "bg", "PETAR", "PETROVIĆ")
    private val maja = student(3, "ns", "MAJA", "MAJIĆ")

    private val settings = FakeSettingsRepository(AppSettings(isHistoryOn = true))
    private val cards = FakeCardRepository()
    private val savedCards = FakeSavedCardRepository().apply {
        for (student in listOf(ana, petar, maja)) owners[uidOf(student)] = student
    }
    private val history = FakeHistoryRepository(settings)
    private val profiles = ProfileRegistry(
        listOf(StubProfile("ns", 0, carriesMealsOver = true), StubProfile("bg", 0, hasTenDayPeriods = true)),
    )

    /** Runs on the clock of the test, like the main thread. */
    private val io by lazy { StandardTestDispatcher() }
    private val today = LocalDate(2026, 12, 22)
    private val lunch = MealBalance(0, 1, 0)

    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    // Who is shown

    @Test
    fun `nothing is loaded before today is known`() = runTest {
        val viewModel = viewModel(today = null)
        assertFalse(state(viewModel).isLoaded)

        viewModel.onToday(today)
        assertEquals(HistoryUiState(isLoaded = true, isOn = true), state(viewModel))
    }

    @Test
    fun `the student of the last card read is selected`() = runTest {
        histories(ana, petar)
        read(petar)

        val state = state(viewModel())

        val bg = ProfileInfo("bg", "University bg", "BG")
        assertEquals(StudentOption(2, "Petar Petrović", Faculty(petar.key.facultyId), "2/24", bg), state.selected)
        assertEquals(listOf(1L, 2L), state.students.map { it.id })
    }

    @Test
    fun `otherwise the one scanned last`() = runTest {
        histories(ana, petar)
        assertEquals(1, state(viewModel()).selected?.id, "no card")

        read(maja)
        assertEquals(1, state(viewModel()).selected?.id, "a saved card without a history")

        read(maja, isSaved = false)
        assertEquals(1, state(viewModel()).selected?.id, "a card that is not saved")
    }

    @Test
    fun `a card that is not saved any more selects the history it still has`() = runTest {
        histories(ana, petar)
        read(petar, isSaved = false)

        val state = state(viewModel())

        assertEquals(petar.id, state.selected?.id)
        assertEquals(UnsavedCard(uidOf(petar), "Petar Petrović"), state.unsavedCard)
    }

    @Test
    fun `a chosen student stays until the next scan`() = runTest {
        histories(ana, petar, maja)
        read(ana)
        val viewModel = viewModel()

        viewModel.onSelectStudent(maja.id)
        assertEquals(maja.id, state(viewModel).selected?.id)

        settings.writeAgain()
        cards.storeAgain()
        assertEquals(maja.id, state(viewModel).selected?.id, "the same card sent again")

        read(petar)
        assertEquals(petar.id, state(viewModel).selected?.id)
    }

    @Test
    fun `a chosen student does not come back with the card that was opened again`() = runTest {
        histories(ana, petar, maja)
        val own = read(ana)
        val viewModel = viewModel()
        viewModel.onSelectStudent(maja.id)
        state(viewModel)

        read(petar)
        state(viewModel)
        cards.show(own)

        assertEquals(ana.id, state(viewModel).selected?.id)
    }

    @Test
    fun `a card opened again while the tab is not shown is a new one too`() = runTest {
        histories(ana, petar, maja)
        val own = read(ana)
        val viewModel = HistoryViewModel(history, savedCards, settings, cards, profiles, io)
        viewModel.onToday(today)
        runCurrent()
        viewModel.onSelectStudent(maja.id)

        read(petar)
        runCurrent()
        cards.show(own)
        runCurrent()
        show(viewModel)

        assertEquals(ana.id, state(viewModel).selected?.id)
    }

    @Test
    fun `coming back to the tab does not start from the student shown before`() = runTest {
        histories(ana, petar)
        read(ana)
        val viewModel = HistoryViewModel(history, savedCards, settings, cards, profiles, io)
        viewModel.onToday(today)
        val shown = backgroundScope.launch { viewModel.uiState.collect() }
        assertEquals(ana.id, state(viewModel).selected?.id)

        shown.cancel()
        advanceTimeBy(6.seconds)
        read(petar)
        assertFalse(state(viewModel).isLoaded)

        show(viewModel)
        assertEquals(petar.id, state(viewModel).selected?.id)
    }

    @Test
    fun `choosing a student returns to the current month and keeps the mode`() = runTest {
        histories(ana, petar, firstDay = LocalDate(2025, 10, 6))
        val viewModel = viewModel()
        viewModel.onSelectMode(PeriodMode.Year)
        state(viewModel)
        viewModel.onEarlier()
        assertEquals(2025, state(viewModel).year)

        viewModel.onSelectStudent(petar.id)

        assertEquals(2026, state(viewModel).year)
    }

    @Test
    fun `a deleted history selects another student`() = runTest {
        histories(ana, petar)
        val viewModel = viewModel()
        viewModel.onSelectStudent(petar.id)

        viewModel.onDeleteStudent(petar.id)
        assertEquals(ana.id, state(viewModel).selected?.id)

        viewModel.onDeleteStudent(ana.id)
        assertEquals(HistoryUiState(isLoaded = true, isOn = true), state(viewModel))
    }

    @Test
    fun `the student shown after a deleted history starts on the current month`() = runTest {
        histories(ana, petar, firstDay = LocalDate(2026, 10, 6))
        val viewModel = viewModel()
        viewModel.onSelectStudent(petar.id)
        viewModel.onOpenMonth(YearMonth(2026, 10))
        assertEquals(YearMonth(2026, 10), state(viewModel).month)

        viewModel.onDeleteStudent(petar.id)

        assertEquals(ana.id, state(viewModel).selected?.id)
        assertEquals(YearMonth(2026, 12), state(viewModel).month)
    }

    @Test
    fun `a student who starts anew stays selected`() = runTest {
        histories(ana, petar)
        val viewModel = viewModel()
        viewModel.onSelectStudent(petar.id)
        assertTrue(assertNotNull(state(viewModel).period).hasMealsEver)

        history.histories.update { listOf(it[0], History(petar, listOf(scan(today, today, startsEmpty = true)))) }

        val state = state(viewModel)
        assertEquals(petar.id, state.selected?.id)
        assertFalse(assertNotNull(state.period).hasMealsEver)
    }

    @Test
    fun `scans that are gone before their student change nothing yet`() = runTest {
        histories(ana)
        val viewModel = viewModel()
        val before = state(viewModel)

        history.histories.update { listOf(History(ana, emptyList())) }

        assertEquals(before, state(viewModel))
    }

    @Test
    fun `a student whose scans cannot be read is not selected`() = runTest {
        history.histories.value = listOf(History(ana, emptyList()))

        val state = state(viewModel())

        assertTrue(state.isLoaded)
        assertNull(state.selected)
        assertNull(state.period)
    }

    // Which period is shown

    @Test
    fun `opens on the current month`() = runTest {
        histories(ana, firstDay = LocalDate(2026, 10, 6))

        val period = assertNotNull(state(viewModel()).period)

        assertEquals(YearMonth(2026, 12), assertIs<MonthSummary>(period.summary).month)
        assertTrue(period.canGoEarlier)
        assertFalse(period.canGoLater)
        assertTrue(period.hasMealsEver)
    }

    @Test
    fun `the arrows stop at the first day and at today`() = runTest {
        histories(ana, firstDay = LocalDate(2026, 11, 30))
        val viewModel = viewModel()

        viewModel.onLater()
        assertEquals(YearMonth(2026, 12), state(viewModel).month)

        viewModel.onEarlier()
        val first = state(viewModel)
        assertEquals(YearMonth(2026, 11), first.month)
        assertEquals(lunch, first.period?.summary?.total)
        assertEquals(false, first.period?.canGoEarlier)
        assertEquals(true, first.period?.canGoLater)

        viewModel.onEarlier()
        assertEquals(YearMonth(2026, 11), state(viewModel).month)
        viewModel.onLater()
        assertEquals(YearMonth(2026, 12), state(viewModel).month)
    }

    @Test
    fun `the arrows stop at the first year and at this one`() = runTest {
        histories(ana, firstDay = LocalDate(2025, 10, 6))
        val viewModel = viewModel()
        viewModel.onSelectMode(PeriodMode.Year)

        viewModel.onLater()
        val last = state(viewModel)
        assertEquals(2026, last.year)
        assertEquals(true, last.period?.canGoEarlier)
        assertEquals(false, last.period?.canGoLater)

        viewModel.onEarlier()
        val first = state(viewModel)
        assertEquals(2025, first.year)
        assertEquals(lunch, first.period?.summary?.total)
        assertEquals(false, first.period?.canGoEarlier)
        assertEquals(true, first.period?.canGoLater)

        viewModel.onEarlier()
        assertEquals(2025, state(viewModel).year)
        viewModel.onLater()
        assertEquals(2026, state(viewModel).year)
    }

    @Test
    fun `the arrows go back to a last transaction from before the first scan`() = runTest {
        history.histories.value = listOf(History(ana, listOf(scan(seen = today, transaction = LocalDate(2025, 11, 5)))))
        val viewModel = viewModel()

        viewModel.onOpenMonth(YearMonth(2025, 12))
        assertEquals(true, state(viewModel).period?.canGoEarlier)
        viewModel.onEarlier()
        assertEquals(YearMonth(2025, 11), state(viewModel).month)
        assertEquals(false, state(viewModel).period?.canGoEarlier)

        viewModel.onSelectMode(PeriodMode.Year)
        assertEquals(2025, state(viewModel).year)
        assertEquals(false, state(viewModel).period?.canGoEarlier)
    }

    @Test
    fun `tapping a month in the year opens it`() = runTest {
        histories(ana, firstDay = LocalDate(2026, 3, 2))
        val viewModel = viewModel()
        viewModel.onSelectMode(PeriodMode.Year)
        state(viewModel)

        viewModel.onOpenMonth(YearMonth(2026, 5))

        assertEquals(YearMonth(2026, 5), state(viewModel).month)
    }

    @Test
    fun `the month and its year are both ready whichever is shown`() = runTest {
        histories(ana, firstDay = LocalDate(2025, 3, 3))
        val viewModel = viewModel()
        viewModel.onOpenMonth(YearMonth(2025, 5))

        PeriodMode.entries.forEach { mode ->
            viewModel.onSelectMode(mode)
            val state = state(viewModel)
            assertEquals(mode, state.mode)
            assertEquals(YearMonth(2025, 5), (state.monthPeriod?.summary as MonthSummary).month)
            assertEquals(2025, (state.yearPeriod?.summary as YearSummary).year)
        }
    }

    @Test
    fun `switching between month and year keeps the place`() = runTest {
        histories(ana, firstDay = LocalDate(2025, 3, 3))
        val viewModel = viewModel()
        viewModel.onOpenMonth(YearMonth(2026, 5))

        viewModel.onSelectMode(PeriodMode.Year)
        assertEquals(2026, state(viewModel).year)
        viewModel.onSelectMode(PeriodMode.Month)
        assertEquals(YearMonth(2026, 5), state(viewModel).month)

        viewModel.onSelectMode(PeriodMode.Year)
        state(viewModel)
        viewModel.onEarlier()
        viewModel.onSelectMode(PeriodMode.Month)
        assertEquals(YearMonth(2025, 5), state(viewModel).month)
    }

    @Test
    fun `a month before the first one is shown as the first one`() = runTest {
        histories(ana, firstDay = LocalDate(2025, 10, 6))
        val viewModel = viewModel()
        viewModel.onOpenMonth(YearMonth(2026, 3))
        viewModel.onSelectMode(PeriodMode.Year)
        state(viewModel)
        viewModel.onEarlier()
        viewModel.onSelectMode(PeriodMode.Month)
        assertEquals(YearMonth(2025, 10), state(viewModel).month)

        viewModel.onLater()

        assertEquals(YearMonth(2025, 11), state(viewModel).month)
    }

    @Test
    fun `the arrows of the year go on from the month that is shown`() = runTest {
        histories(ana, firstDay = LocalDate(2025, 10, 6))
        val viewModel = viewModel()
        viewModel.onOpenMonth(YearMonth(2026, 3))
        viewModel.onSelectMode(PeriodMode.Year)
        state(viewModel)

        viewModel.onEarlier()
        state(viewModel)
        viewModel.onLater()
        viewModel.onSelectMode(PeriodMode.Month)

        assertEquals(YearMonth(2026, 10), state(viewModel).month)
    }

    @Test
    fun `a scan returns to the current month and keeps the mode`() = runTest {
        histories(ana, firstDay = LocalDate(2025, 10, 6))
        read(ana)
        val viewModel = viewModel()
        viewModel.onOpenMonth(YearMonth(2025, 11))
        assertEquals(YearMonth(2025, 11), state(viewModel).month)

        read(ana)
        assertEquals(YearMonth(2026, 12), state(viewModel).month)

        viewModel.onSelectMode(PeriodMode.Year)
        state(viewModel)
        viewModel.onEarlier()
        assertEquals(2025, state(viewModel).year)

        read(ana)
        assertEquals(2026, state(viewModel).year)
    }

    @Test
    fun `a clock behind the first scan shows its own month with both arrows off`() = runTest {
        histories(ana, firstDay = LocalDate(2026, 12, 14))
        val viewModel = viewModel(today = LocalDate(2026, 11, 3))

        for (mode in PeriodMode.entries) {
            viewModel.onSelectMode(mode)
            val state = state(viewModel)
            if (mode == PeriodMode.Month) assertEquals(YearMonth(2026, 11), state.month) else assertEquals(2026, state.year)
            assertEquals(false, state.period?.canGoEarlier, "$mode")
            assertEquals(false, state.period?.canGoLater, "$mode")
        }
    }

    @Test
    fun `a new scan is counted`() = runTest {
        histories(ana)
        val viewModel = viewModel()
        assertEquals(1, state(viewModel).period?.summary?.total?.total)

        history.histories.update { (own) ->
            val dinner = scan(today, today, MealBalance(0, 1, 1), id = 2, counter = 103)
            listOf(own.copy(scans = own.scans + dinner))
        }

        assertEquals(MealBalance(0, 1, 1), state(viewModel).period?.summary?.total)
    }

    @Test
    fun `whether meals carry over is up to the city`() = runTest {
        // A dinner forgotten in November shows only in a balance that goes on in the new month.
        val november = LocalDate(2026, 11, 30)
        val december = LocalDate(2026, 12, 2)
        val scans = listOf(
            scan(november, november, balance = MealBalance(10, 20, 15), left = MealBalance(5, 5, 5)),
            scan(december, december, id = 2, counter = 106, balance = MealBalance(10, 19, 14), left = MealBalance(31, 31, 31)),
        )
        history.histories.value = listOf(History(ana, scans), History(petar, scans))
        val viewModel = viewModel()
        viewModel.onSelectMode(PeriodMode.Year)
        assertEquals(MealBalance(0, 2, 1), state(viewModel).period?.summary?.total)

        viewModel.onSelectStudent(petar.id)

        assertEquals(MealBalance(0, 2, 0), state(viewModel).period?.summary?.total)
    }

    @Test
    fun `whether left to buy expires every ten days is up to the city`() = runTest {
        val before = LocalDate(2026, 12, 9)
        val after = LocalDate(2026, 12, 12)
        val scans = listOf(
            scan(before, before, balance = MealBalance(0, 6, 0), left = MealBalance(31, 21, 31)),
            scan(after, after, id = 2, counter = 102, balance = MealBalance(0, 5, 0), left = MealBalance(21, 21, 21)),
        )
        history.histories.value = listOf(History(ana, scans), History(petar, scans))
        val viewModel = viewModel()
        assertEquals(MealBalance(10, 2, 10), state(viewModel).period?.summary?.total)

        viewModel.onSelectStudent(petar.id)

        assertEquals(MealBalance(0, 2, 0), state(viewModel).period?.summary?.total)
    }

    // The meals before a month's first scan

    @Test
    fun `a month that needs an answer carries the question`() = runTest {
        historiesToAskAbout(ana)

        val asked = assertNotNull(state(viewModel()).month().asked)

        assertEquals(LocalDate(2026, 12, 1)..monday, asked.days)
        assertEquals(MealBalance(0, 4, 0), asked.suggested)
    }

    @Test
    fun `another month does not carry the question`() = runTest {
        historiesToAskAbout(ana)
        val viewModel = viewModel(today = LocalDate(2027, 1, 5))

        val later = state(viewModel)
        assertEquals(YearMonth(2027, 1), later.month)
        assertNull(later.month().asked)

        viewModel.onEarlier()
        assertNotNull(state(viewModel).month().asked)
    }

    @Test
    fun `an answer adds its meals to the month and the year`() = runTest {
        historiesToAskAbout(ana)
        val viewModel = viewModel()
        val before = state(viewModel)
        assertEquals(lunch, before.monthPeriod?.summary?.total)
        assertEquals(lunch, before.yearPeriod?.summary?.total)

        viewModel.onAnswerUndated(ana.id, assertNotNull(before.month().asked), MealBalance(0, 6, 0))

        val state = state(viewModel)
        assertEquals(MealBalance(0, 7, 0), state.monthPeriod?.summary?.total)
        assertEquals(MealBalance(0, 7, 0), state.yearPeriod?.summary?.total)
        assertEquals(MealBalance(0, 6, 0), state.month().undated.single().left)
        assertNull(state.month().asked)
    }

    @Test
    fun `a closed question can still be answered`() = runTest {
        historiesToAskAbout(ana)
        val viewModel = viewModel()
        assertNotNull(state(viewModel).month().asked)

        viewModel.onCloseQuestion(ana.id, YearMonth(2026, 12))

        val closed = state(viewModel).month()
        assertNull(closed.asked)
        assertEquals(lunch, closed.total)

        viewModel.onAnswerUndated(ana.id, closed.undated.single(), MealBalance(0, 6, 0))

        assertEquals(MealBalance(0, 7, 0), state(viewModel).month().total)
    }

    @Test
    fun `an answer goes to the student it was about`() = runTest {
        historiesToAskAbout(ana, petar)
        val viewModel = viewModel()
        val asked = assertNotNull(state(viewModel).month().asked)
        viewModel.onSelectStudent(petar.id)
        val before = state(viewModel)

        viewModel.onAnswerUndated(ana.id, asked, MealBalance(0, 6, 0))

        assertEquals(before, state(viewModel))
        viewModel.onSelectStudent(ana.id)
        assertEquals(MealBalance(0, 7, 0), state(viewModel).month().total)
    }

    @Test
    fun `closing the question goes to the student it was about`() = runTest {
        historiesToAskAbout(ana, petar)
        val viewModel = viewModel()
        viewModel.onSelectStudent(petar.id)
        val before = state(viewModel)
        assertNotNull(before.month().asked)

        viewModel.onCloseQuestion(ana.id, YearMonth(2026, 12))

        assertEquals(before, state(viewModel))
        viewModel.onSelectStudent(ana.id)
        assertNull(state(viewModel).month().asked)
    }

    @Test
    fun `a student is not shown before the answers are read`() = runTest {
        historiesToAskAbout(ana)
        history.answer(ana.id, MonthAnswer(YearMonth(2026, 12), eaten = null))
        val isRead = CompletableDeferred<Unit>()
        val slow = object : HistoryRepository by history {
            override fun history(studentId: Long) = flow {
                isRead.await()
                emitAll(history.history(studentId))
            }
        }
        val viewModel = viewModel(history = slow)
        assertFalse(state(viewModel).isLoaded)

        isRead.complete(Unit)

        assertEquals(ana.id, state(viewModel).selected?.id)
        assertNull(state(viewModel).month().asked)
    }

    /** Before the tenth in Belgrade only one number fits, but that one can be wrong too. */
    @Test
    fun `a start that needs no question can be changed and stays changeable at none`() = runTest {
        val november = LocalDate(2026, 11, 28)
        val december = LocalDate(2026, 12, 5)
        val scans = listOf(
            scan(november, november),
            scan(december, december, id = 2, counter = 103, balance = MealBalance(0, 6, 0), left = MealBalance(31, 21, 31)),
        )
        history.histories.value = listOf(History(petar, scans))
        val viewModel = viewModel()
        fun line() = state(viewModel).month().undated.single { it.start != null }
        assertNull(state(viewModel).month().asked)
        assertEquals(MealBalance(0, 3, 0), line().left)

        viewModel.onAnswerUndated(petar.id, line(), MealBalance(0, 2, 0))
        assertEquals(MealBalance(0, 2, 0), line().left)
        assertEquals(MealBalance(0, 3, 0), state(viewModel).month().total)

        viewModel.onAnswerUndated(petar.id, line(), MealBalance.NONE)
        assertEquals(MealBalance.NONE, line().left)
        assertEquals(MealBalance(0, 3, 0), line().suggested)
        assertEquals(lunch, state(viewModel).month().total)
    }

    @Test
    fun `an answer about undated meals stays after a later scan`() = runTest {
        historiesWithUndatedMeals(ana)
        val viewModel = viewModel()
        val line = state(viewModel).month().undated.single()
        viewModel.onAnswerUndated(ana.id, line, MealBalance(0, 2, 0))

        val later = scan(monday, monday, id = 3, counter = 130, left = MealBalance(31, 17, 31))
        history.histories.update { (own) -> listOf(own.copy(scans = own.scans + later)) }

        val lines = state(viewModel).month().undated
        assertEquals(MealBalance(0, 2, 0), lines.single { it.days == line.days }.left)
        assertEquals(1, lines.count { it.days != line.days }, "the later scan has a line of its own")
    }

    @Test
    fun `a meal added on the first logged day is counted once when it is scanned after an answer`() = runTest {
        historiesToAskAbout(ana)
        val viewModel = viewModel()
        viewModel.onSetMeals(ana.id, state(viewModel).day(today.day), Meal.Dinner, 1)
        val asked = assertNotNull(state(viewModel).month().asked)
        viewModel.onAnswerUndated(ana.id, asked, MealBalance(0, 5, 2))
        val total = state(viewModel).month().total
        assertEquals(3, total.dinner)

        val later = scan(today, today, MealBalance(0, 1, 1), id = 2, counter = 103, left = MealBalance(31, 21, 31))
        history.histories.update { (own) -> listOf(own.copy(scans = own.scans + later)) }

        assertEquals(total.dinner, state(viewModel).month().total.dinner)
    }

    @Test
    fun `an answer follows the meals added on the last day of its line`() = runTest {
        historiesWithUndatedMeals(ana)
        val viewModel = viewModel()
        fun line() = state(viewModel).month().undated.single { it.start == null }
        fun onLastDay() = historyOf(ana).undatedAnswers.single().onLastDay
        val last = line().days.endInclusive.day
        viewModel.onAnswerUndated(ana.id, line(), line().left + MealBalance(0, 0, 2))
        assertEquals(MealBalance.NONE, onLastDay())

        viewModel.onSetMeals(ana.id, state(viewModel).day(last), Meal.Dinner, 1)
        viewModel.onSetMeals(ana.id, state(viewModel).day(last), Meal.Dinner, 2)
        assertEquals(MealBalance(0, 0, 2), onLastDay())
        assertEquals(0, line().left.dinner)

        viewModel.onSetMeals(ana.id, state(viewModel).day(last), Meal.Dinner, 0)
        assertEquals(MealBalance.NONE, onLastDay())
        assertEquals(2, line().left.dinner)
    }

    @Test
    fun `an answer given while a day is being changed is kept`() = runTest {
        historiesWithUndatedMeals(ana)
        val isFree = CompletableDeferred<Unit>()
        var isSlow = false
        val slow = object : HistoryRepository by history {
            override suspend fun setDayMeal(
                studentId: Long,
                date: LocalDate,
                meal: Meal,
                count: Int?,
                answers: List<MonthAnswer>,
                undatedAnswers: List<UndatedAnswer>,
            ) {
                if (isSlow) isFree.await()
                history.setDayMeal(studentId, date, meal, count, answers, undatedAnswers)
            }
        }
        val viewModel = viewModel(history = slow)
        fun line() = state(viewModel).month().undated.single { it.start == null }
        viewModel.onAnswerUndated(ana.id, line(), MealBalance(0, 4, 2))
        val answered = line()
        isSlow = true

        viewModel.onSetMeals(ana.id, state(viewModel).day(answered.days.endInclusive.day), Meal.Dinner, 1)
        runCurrent()
        viewModel.onAnswerUndated(ana.id, answered, MealBalance(0, 1, 1))
        runCurrent()
        isFree.complete(Unit)

        assertEquals(MealBalance(0, 1, 1), historyOf(ana).undatedAnswers.single().eaten)
    }

    /** With its card saved, the student is still there after the delete, with a history that starts anew. */
    @Test
    fun `a meal still being added goes with its history`() = runTest {
        histories(ana)
        val startsAnew = object : HistoryRepository by history {
            override suspend fun deleteHistory(studentId: Long) =
                history.histories.update { listOf(History(ana, listOf(scan(today, today, startsEmpty = true)))) }
        }
        val viewModel = viewModel(history = startsAnew)
        val day = state(viewModel).day(monday.day)

        viewModel.onSetMeals(ana.id, day, Meal.Dinner, 1)
        viewModel.onDeleteStudent(ana.id)

        assertEquals(emptyList(), historyOf(ana).dayMeals)
    }

    @Test
    fun `a day is not changed while its history cannot be read`() = runTest {
        historiesWithUndatedMeals(ana)
        var isFailing = false
        val failing = object : HistoryRepository by history {
            override fun history(studentId: Long) =
                if (isFailing) flowOf(SavedHistory(emptyList(), emptyList())) else history.history(studentId)
        }
        val viewModel = viewModel(history = failing)
        val day = state(viewModel).day(17)
        isFailing = true

        viewModel.onSetMeals(ana.id, day, Meal.Dinner, 1)

        assertEquals(emptyList(), historyOf(ana).dayMeals)
    }

    // Saving and turning on

    @Test
    fun `a card that is not saved is offered even after its notice was closed`() = runTest {
        histories(ana)
        val dump = read(petar, isSaved = false)
        savedCards.dismissNotice(dump.uid)
        val viewModel = viewModel()

        val offered = state(viewModel)
        assertEquals(UnsavedCard(dump.uid, "Petar Petrović"), offered.unsavedCard)
        assertEquals(ana.id, offered.selected?.id)

        viewModel.onSaveCard(dump.uid)
        assertNull(state(viewModel).unsavedCard)
        assertEquals(mapOf(petar.id to dump), savedCards.copies.value)
    }

    @Test
    fun `only the card that was asked about is saved`() = runTest {
        val petars = read(petar, isSaved = false)
        val viewModel = viewModel()
        val asked = assertNotNull(state(viewModel).unsavedCard)
        assertEquals(petars.uid, asked.uid)

        // Read before the question about the first card is gone.
        read(maja, isSaved = false)
        assertEquals(asked, viewModel.uiState.value.unsavedCard)
        viewModel.onSaveCard(asked.uid)
        runCurrent()

        assertEquals(emptyMap(), savedCards.copies.value)
    }

    @Test
    fun `a card just saved is shown on the current month`() = runTest {
        histories(ana, petar, maja, firstDay = LocalDate(2026, 10, 6))
        read(petar, isSaved = false)
        val viewModel = viewModel()
        viewModel.onSelectStudent(maja.id)
        viewModel.onOpenMonth(YearMonth(2026, 11))
        assertEquals(YearMonth(2026, 11), state(viewModel).month)

        viewModel.onSaveCard(uidOf(petar))

        assertEquals(petar.id, state(viewModel).selected?.id)
        assertEquals(YearMonth(2026, 12), state(viewModel).month)
    }

    @Test
    fun `a card without a name is offered without one`() = runTest {
        val nameless = petar.copy(details = petar.details.copy(firstName = null, lastName = null))
        savedCards.owners[uidOf(petar)] = nameless
        read(petar, isSaved = false)

        assertEquals(UnsavedCard(uidOf(petar), name = null), state(viewModel()).unsavedCard)
    }

    @Test
    fun `a saved card and one that is not eligible are not offered`() = runTest {
        val viewModel = viewModel()
        read(ana)
        assertNull(state(viewModel).unsavedCard)

        cards.show(CardDump("04FF", readAtEpochMillis = 99, apps = emptyList()))
        assertNull(state(viewModel).unsavedCard)
    }

    @Test
    fun `nothing is offered while history is off`() = runTest {
        settings.setHistoryOn(false)
        read(petar, isSaved = false)

        assertEquals(HistoryUiState(isLoaded = true, isOn = false), state(viewModel()))
    }

    @Test
    fun `history stays readable while off`() = runTest {
        histories(ana)
        val viewModel = viewModel()
        val on = state(viewModel)

        settings.setHistoryOn(false)

        assertEquals(on.copy(isOn = false), state(viewModel))
    }

    @Test
    fun `turning on here does not save the card on screen`() = runTest {
        settings.setHistoryOn(false)
        read(petar, isSaved = false)
        val viewModel = viewModel()

        viewModel.onTurnOn()

        assertTrue(state(viewModel).isOn)
        assertEquals(listOf(true), history.switches)
        assertEquals(emptyMap(), savedCards.copies.value)
    }

    /** Like the real one, which starts the histories first and is only then on. */
    private fun startingFirst(isStarted: CompletableDeferred<Unit>) = object : HistoryRepository by history {
        override suspend fun setOn(isOn: Boolean) {
            histories(ana)
            isStarted.await()
            history.setOn(isOn)
        }
    }

    @Test
    fun `while history is being turned on the screen stays as it was`() = runTest {
        settings.setHistoryOn(false)
        val isStarted = CompletableDeferred<Unit>()
        val viewModel = viewModel(history = startingFirst(isStarted))
        val before = state(viewModel)
        assertNull(before.selected)

        viewModel.onTurnOn()
        assertEquals(before, state(viewModel))

        isStarted.complete(Unit)
        val after = state(viewModel)
        assertTrue(after.isOn)
        assertEquals(ana.id, after.selected?.id)

        settings.setHistoryOn(false)
        assertFalse(state(viewModel).isOn)
    }

    @Test
    fun `a database that hangs while turning on does not hold up the screen`() = runTest {
        settings.setHistoryOn(false)
        val viewModel = viewModel(history = startingFirst(CompletableDeferred()))

        viewModel.onTurnOn()
        runCurrent()
        advanceTimeBy(3.seconds)

        assertEquals(ana.id, state(viewModel).selected?.id)
        assertFalse(state(viewModel).isOn)
    }

    @Test
    fun `reading cards is left to the card screen`() = runTest {
        val withoutScans = object : CardRepository by cards {
            override val scans: Flow<ScanEvent> = flow { error("a second NFC read") }
        }
        val viewModel = HistoryViewModel(history, savedCards, settings, withoutScans, profiles, io)
        viewModel.onToday(today)
        show(viewModel)

        assertTrue(state(viewModel).isLoaded)
    }

    @Test
    fun `the meals are worked out away from the main thread`() = runTest {
        histories(ana)
        val elsewhere = TestCoroutineScheduler()
        val viewModel = HistoryViewModel(history, savedCards, settings, cards, profiles, StandardTestDispatcher(elsewhere))
        viewModel.onToday(today)
        show(viewModel)
        assertFalse(state(viewModel).isLoaded)

        elsewhere.runCurrent()

        assertEquals(ana.id, state(viewModel).selected?.id)
    }

    // The streak

    private val oneDay get() = StreakDays(today..today, 1)

    @Test
    fun `the streak is the same for every period`() = runTest {
        histories(ana, firstDay = LocalDate(2026, 11, 30))
        history.histories.update { (own) -> listOf(own.copy(scans = own.scans + scan(today, today, id = 2, counter = 103))) }
        val viewModel = viewModel()
        assertEquals(MealStreak(oneDay, oneDay), state(viewModel).streak)

        viewModel.onEarlier()
        assertEquals(MealStreak(oneDay, oneDay), state(viewModel).streak)

        viewModel.onSelectMode(PeriodMode.Year)
        assertEquals(MealStreak(oneDay, oneDay), state(viewModel).streak)
    }

    @Test
    fun `each student has their own streak`() = runTest {
        val monday = LocalDate(2026, 12, 21)
        history.histories.value = listOf(
            History(ana, listOf(scan(today, today))),
            History(petar, listOf(scan(monday, monday), scan(today, today, id = 2, counter = 103))),
        )
        val viewModel = viewModel()
        assertEquals(MealStreak(oneDay, oneDay), state(viewModel).streak)

        val bothDays = StreakDays(monday..today, 2)
        viewModel.onSelectStudent(petar.id)
        assertEquals(MealStreak(bothDays, bothDays), state(viewModel).streak)
    }

    @Test
    fun `the streak holds through the next day and ends after it`() = runTest {
        histories(ana)
        val viewModel = viewModel()

        viewModel.onToday(LocalDate(2026, 12, 23))
        assertEquals(MealStreak(oneDay, oneDay), state(viewModel).streak)

        viewModel.onToday(LocalDate(2026, 12, 24))
        assertEquals(MealStreak(null, oneDay), state(viewModel).streak)
    }

    @Test
    fun `a history that starts anew has no streak`() = runTest {
        history.histories.value = listOf(History(ana, listOf(scan(today, today, startsEmpty = true))))

        val state = state(viewModel())

        assertNotNull(state.period)
        assertNull(state.streak)
    }

    // What the student entered

    @Test
    fun `the meals and notes the student entered are shown`() = runTest {
        histories(ana)
        val monday = LocalDate(2026, 12, 21)
        history.histories.update { (own) ->
            listOf(
                own.copy(
                    dayMeals = listOf(DayMeal(monday, Meal.Dinner, 1)),
                    notes = listOf(MealNote(monday, Meal.Dinner, "Bean soup")),
                ),
            )
        }

        val state = state(viewModel())

        val day = assertIs<MonthSummary>(state.period?.summary).days[20]
        assertEquals(MealBalance(0, 0, 1), day.meals)
        assertEquals(mapOf(Meal.Dinner to "Bean soup"), day.notes)
        assertEquals(MealBalance(0, 1, 1), state.period?.summary?.total)
        assertTrue(assertNotNull(state.period).hasMealsEver)
    }

    @Test
    fun `an added meal is in the month and the year`() = runTest {
        histories(ana)
        val viewModel = viewModel()

        viewModel.onSetMeals(ana.id, state(viewModel).day(21), Meal.Dinner, 1)

        val state = state(viewModel)
        assertEquals(listOf(DayMeal(monday, Meal.Dinner, 1)), historyOf(ana).dayMeals)
        assertEquals(MealBalance(0, 1, 1), state.monthPeriod?.summary?.total)
        assertEquals(MealBalance(0, 1, 1), state.yearPeriod?.summary?.total)
    }

    @Test
    fun `a number the app counts anyway is not kept`() = runTest {
        histories(ana)
        val viewModel = viewModel()
        viewModel.onSetMeals(ana.id, state(viewModel).day(22), Meal.Lunch, 1)
        viewModel.onSetMeals(ana.id, state(viewModel).day(21), Meal.Dinner, 1)
        assertEquals(listOf(DayMeal(monday, Meal.Dinner, 1)), historyOf(ana).dayMeals)

        viewModel.onSetMeals(ana.id, state(viewModel).day(21), Meal.Dinner, 0)

        assertEquals(MealBalance.NONE, state(viewModel).day(21).meals)
        assertEquals(emptyList(), historyOf(ana).dayMeals)
    }

    @Test
    fun `an added meal goes on the streak without adding to its number`() = runTest {
        histories(ana, firstDay = monday)
        val viewModel = viewModel()

        viewModel.onSetMeals(ana.id, state(viewModel).day(22), Meal.Dinner, 1)

        assertEquals(StreakDays(monday..today, 1), state(viewModel).streak?.current)
    }

    @Test
    fun `a note stays with its meal until it is cleared`() = runTest {
        histories(ana)
        val viewModel = viewModel()
        viewModel.onSetMeals(ana.id, state(viewModel).day(21), Meal.Dinner, 1)

        viewModel.onNote(ana.id, monday, Meal.Dinner, " Bean soup\n")
        assertEquals(mapOf(Meal.Dinner to "Bean soup"), state(viewModel).day(21).notes)

        viewModel.onSetMeals(ana.id, state(viewModel).day(21), Meal.Dinner, 0)
        assertEquals(mapOf(Meal.Dinner to "Bean soup"), state(viewModel).day(21).notes)

        viewModel.onNote(ana.id, monday, Meal.Dinner, " \n ")
        assertEquals(emptyMap(), state(viewModel).day(21).notes)
        assertEquals(emptyList(), historyOf(ana).notes)
    }

    @Test
    fun `a note is stored although the screen is closed meanwhile`() = runTest {
        histories(ana)
        val isFree = CompletableDeferred<Unit>()
        val busy = object : HistoryRepository by history {
            override suspend fun setNote(studentId: Long, date: LocalDate, meal: Meal, text: String?) {
                isFree.await()
                history.setNote(studentId, date, meal, text)
            }
        }
        val viewModel = viewModel(history = busy)

        viewModel.onNote(ana.id, today, Meal.Lunch, "Bean soup")
        viewModel.viewModelScope.cancel()
        isFree.complete(Unit)
        runCurrent()

        assertEquals(listOf(MealNote(today, Meal.Lunch, "Bean soup")), historyOf(ana).notes)
    }

    @Test
    fun `an answer about undated meals is kept for their days`() = runTest {
        historiesWithUndatedMeals(ana)
        val viewModel = viewModel()
        val line = state(viewModel).month().undated.single()
        assertEquals(MealBalance(0, 4, 0), line.left)

        viewModel.onAnswerUndated(ana.id, line, MealBalance(0, 2, 0))

        assertEquals(MealBalance(0, 2, 0), state(viewModel).month().undated.single().left)
        assertEquals(listOf(UndatedAnswer(line.days, MealBalance(0, 2, 0), MealBalance.NONE)), historyOf(ana).undatedAnswers)
        assertEquals(emptyList(), historyOf(ana).answers)

        viewModel.onAnswerUndated(ana.id, state(viewModel).month().undated.single(), line.suggested)

        assertEquals(MealBalance(0, 4, 0), state(viewModel).month().undated.single().left)
        assertEquals(emptyList(), historyOf(ana).undatedAnswers)
    }

    @Test
    fun `an answer about the start of a month is kept as its total`() = runTest {
        historiesWithUndatedMeals(ana)
        val viewModel = viewModel()
        val asked = assertNotNull(state(viewModel).month().asked)

        viewModel.onAnswerUndated(ana.id, asked, MealBalance(0, 5, 0))

        // With the lunch that the first scan shows.
        assertEquals(listOf(MonthAnswer(YearMonth(2026, 12), MealBalance(0, 6, 0), MealBalance.NONE)), historyOf(ana).answers)
        assertEquals(emptyList(), historyOf(ana).undatedAnswers)
    }

    @Test
    fun `what is entered goes to the student it was about`() = runTest {
        // Both of one city, so that their lines are the same.
        historiesWithUndatedMeals(ana, maja)
        val viewModel = viewModel()
        viewModel.onSelectStudent(maja.id)
        val before = state(viewModel)

        viewModel.onSetMeals(ana.id, before.day(21), Meal.Dinner, 1)
        viewModel.onNote(ana.id, monday, Meal.Dinner, "Bean soup")
        viewModel.onAnswerUndated(ana.id, before.month().undated.single(), MealBalance(0, 2, 0))

        assertEquals(before, state(viewModel))
        assertEquals(History(maja, historyOf(ana).scans), historyOf(maja))
        assertEquals(1, historyOf(ana).dayMeals.size)
        assertEquals(1, historyOf(ana).notes.size)
        assertEquals(1, historyOf(ana).undatedAnswers.size)
    }

    @Test
    fun `a day can be changed while history is off`() = runTest {
        settings.setHistoryOn(false)
        histories(ana)
        val viewModel = viewModel()

        viewModel.onSetMeals(ana.id, state(viewModel).day(21), Meal.Dinner, 1)
        viewModel.onNote(ana.id, monday, Meal.Dinner, "Bean soup")

        assertEquals(MealBalance(0, 0, 1), state(viewModel).day(21).meals)
        assertEquals(mapOf(Meal.Dinner to "Bean soup"), state(viewModel).day(21).notes)
    }

    private val monday = LocalDate(2026, 12, 21)

    private fun TestScope.historyOf(student: SavedStudent): History {
        runCurrent()
        return history.histories.value.single { it.student.id == student.id }
    }

    private fun HistoryUiState.month() = assertIs<MonthSummary>(monthPeriod?.summary)

    private fun HistoryUiState.day(day: Int): CalendarDay = month().days[day - 1]

    /** Four lunches between two scans have no day, and the start of the month is still to be asked about. */
    private fun historiesWithUndatedMeals(vararg students: SavedStudent) {
        val left = MealBalance(31, 21, 31)
        val before = LocalDate(2026, 12, 14)
        val after = LocalDate(2026, 12, 18)
        val scans = listOf(
            scan(before, before, balance = MealBalance(0, 6, 0), left = left),
            scan(after, after, id = 2, counter = 115, balance = MealBalance(0, 1, 0), left = left),
        )
        history.histories.value = students.map { History(it, scans) }
    }

    private fun TestScope.viewModel(
        today: LocalDate? = this@HistoryViewModelTest.today,
        history: HistoryRepository = this@HistoryViewModelTest.history,
    ): HistoryViewModel {
        val viewModel = HistoryViewModel(history, savedCards, settings, cards, profiles, io)
        today?.let(viewModel::onToday)
        show(viewModel)
        return viewModel
    }

    private fun TestScope.show(viewModel: HistoryViewModel) {
        backgroundScope.launch { viewModel.uiState.collect() }
        runCurrent()
    }

    private fun TestScope.state(viewModel: HistoryViewModel): HistoryUiState {
        runCurrent()
        return viewModel.uiState.value
    }

    private val HistoryUiState.month: YearMonth get() = assertIs<MonthSummary>(period?.summary).month
    private val HistoryUiState.year: Int get() = assertIs<YearSummary>(period?.summary).year

    /** Each with one scan that shows a lunch on [firstDay]. The one scanned last comes first. */
    private fun histories(vararg students: SavedStudent, firstDay: LocalDate = today) {
        history.histories.value = students.map { History(it, listOf(scan(firstDay, firstDay))) }
    }

    /** Each with the first scan of a month, which shows one lunch of the five that are gone. */
    private fun historiesToAskAbout(vararg students: SavedStudent) {
        val first = scan(today, today, balance = MealBalance(0, 5, 0), left = MealBalance(31, 21, 31))
        history.histories.value = students.map { History(it, listOf(first)) }
    }

    private var reads = 0

    /** Like a scan of the student's card, which replaces the copy when it is saved. */
    private suspend fun read(student: SavedStudent, isSaved: Boolean = true): CardDump {
        val dump = CardDump(uidOf(student), readAtEpochMillis = ++reads * 1_000L, apps = emptyList())
        cards.show(dump)
        if (isSaved) savedCards.save(dump) else savedCards.deleteCard(dump)
        return dump
    }

    private fun student(id: Long, profileId: String, firstName: String, lastName: String) = SavedStudent(
        id = id,
        key = StudentKey(profileId, facultyId = 1, index = "$id/24"),
        details = StudentDetails(firstName, lastName, studyYear = 1, studyLevel = StudyLevel.Undergraduate),
    )

    private fun uidOf(student: SavedStudent) = "04AA0${student.id}"

    private fun scan(
        seen: LocalDate,
        transaction: LocalDate,
        meals: MealBalance = lunch,
        id: Long = 1,
        counter: Int = 100,
        balance: MealBalance = MealBalance.NONE,
        left: MealBalance? = null,
        startsEmpty: Boolean = false,
    ): SavedScan {
        val instant = seen.atTime(LocalTime(20, 0)).toInstant(CARD_TIME_ZONE)
        val numbers = ScanNumbers(
            cardUid = "04AA",
            balanceMonth = YearMonth(seen.year, seen.month),
            balance = balance,
            leftToBuy = left,
            nextMonth = null,
            counter = counter,
            lastTransactionDate = transaction,
            lastTransactionMeals = meals,
            cashRsd = null,
        )
        return SavedScan(id, instant, instant, numbers, startsEmpty)
    }
}
