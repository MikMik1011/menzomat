package st.misa.menzomat.history.presentation

import android.os.LocaleList
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasProgressBarRangeInfo
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateRange
import kotlinx.datetime.YearMonth
import kotlinx.datetime.minus
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString
import org.junit.Rule
import org.junit.Test
import st.misa.menzomat.MainNavigation
import st.misa.menzomat.MainTab
import st.misa.menzomat.assertNoWordIsBroken
import st.misa.menzomat.card.domain.model.Faculty
import st.misa.menzomat.card.domain.model.Meal
import st.misa.menzomat.card.domain.model.MealBalance
import st.misa.menzomat.card.domain.model.NfcStatus
import st.misa.menzomat.card.presentation.card.ProfileInfo
import st.misa.menzomat.history.domain.meals.CalendarDay
import st.misa.menzomat.history.domain.meals.MealRecord
import st.misa.menzomat.history.domain.meals.MealStreak
import st.misa.menzomat.history.domain.meals.MonthSummary
import st.misa.menzomat.history.domain.meals.PeriodSummary
import st.misa.menzomat.history.domain.meals.YearSummary
import st.misa.menzomat.rememberMainTabs
import st.misa.menzomat.shared.resources.Res
import st.misa.menzomat.shared.resources.card_save
import st.misa.menzomat.shared.resources.card_save_confirm
import st.misa.menzomat.shared.resources.delete_data_confirm
import st.misa.menzomat.shared.resources.faculty_ns_pmf
import st.misa.menzomat.shared.resources.faculty_number
import st.misa.menzomat.shared.resources.history_about
import st.misa.menzomat.shared.resources.history_days_one
import st.misa.menzomat.shared.resources.history_days_other
import st.misa.menzomat.shared.resources.history_delete
import st.misa.menzomat.shared.resources.history_delete_title
import st.misa.menzomat.shared.resources.history_description
import st.misa.menzomat.shared.resources.history_earlier
import st.misa.menzomat.shared.resources.history_later
import st.misa.menzomat.shared.resources.history_month
import st.misa.menzomat.shared.resources.history_no_meals
import st.misa.menzomat.shared.resources.history_not_eaten
import st.misa.menzomat.shared.resources.history_not_known
import st.misa.menzomat.shared.resources.history_off
import st.misa.menzomat.shared.resources.history_privacy
import st.misa.menzomat.shared.resources.history_save_name
import st.misa.menzomat.shared.resources.history_scan_every_meal
import st.misa.menzomat.shared.resources.history_streak
import st.misa.menzomat.shared.resources.history_streak_best
import st.misa.menzomat.shared.resources.history_title
import st.misa.menzomat.shared.resources.history_turn_on
import st.misa.menzomat.shared.resources.history_undated
import st.misa.menzomat.shared.resources.history_year
import st.misa.menzomat.shared.resources.meal_times
import st.misa.menzomat.shared.resources.meals_breakfast
import st.misa.menzomat.shared.resources.meals_dinner
import st.misa.menzomat.shared.resources.meals_lunch
import st.misa.menzomat.shared.resources.nav_history
import st.misa.menzomat.shared.resources.nfc_disabled_action
import st.misa.menzomat.shared.resources.nfc_disabled_title
import st.misa.menzomat.shared.resources.profile_ns
import st.misa.menzomat.shared.resources.prompt_title
import st.misa.menzomat.testPlatform
import st.misa.menzomat.ui.platform.LocalPlatformServices
import st.misa.menzomat.ui.theme.MenzomatTheme
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class HistoryScreenTest {
    @get:Rule
    val rule = createComposeRule()

    private fun string(res: StringResource, vararg args: Any): String = runBlocking { getString(res, *args) }

    private val ns = ProfileInfo("ns", "Novi Sad", "NS")
    private val ana = StudentOption(1, "Ana Anić", Faculty(4, "ns-pmf"), "209/22", ns)
    private val marko = StudentOption(2, "Marko Marković", Faculty(4, "ns-pmf"), "15/23", ProfileInfo("bg", "Beograd", "BG"))
    private val today = LocalDate(2026, 12, 22)
    private val december = YearMonth(2026, 12)

    private fun month(
        meals: Map<Int, MealBalance> = mapOf(17 to MealBalance(0, 1, 2)),
        undated: List<MealRecord> = emptyList(),
        month: YearMonth = december,
    ) = MonthSummary(
        month = month,
        days = month.days.map { date ->
            CalendarDay(date, meals[date.day] ?: MealBalance(0, 0, 0), emptySet(), undated.any { date in it.days })
        },
        undated = undated,
        total = (meals.values + undated.map { it.meals }).fold(MealBalance(0, 0, 0), MealBalance::plus),
    )

    private val year = YearSummary(
        year = 2026,
        months = List(12) { if (it == 11) MealBalance(0, 1, 2) else MealBalance(0, 0, 0) },
        total = MealBalance(0, 1, 2),
    )

    private fun state(
        summary: PeriodSummary = month(),
        students: List<StudentOption> = listOf(ana),
        isOn: Boolean = true,
        unsavedCard: UnsavedCard? = null,
        canGoEarlier: Boolean = true,
        canGoLater: Boolean = true,
        hasMealsEver: Boolean = true,
        streak: MealStreak? = null,
    ) = HistoryUiState(
        isLoaded = true,
        isOn = isOn,
        unsavedCard = unsavedCard,
        students = students,
        selected = students.first(),
        mode = if (summary is YearSummary) PeriodMode.Year else PeriodMode.Month,
        monthPeriod = ShownPeriod(summary as? MonthSummary ?: month(), canGoEarlier, canGoLater, hasMealsEver),
        yearPeriod = ShownPeriod(summary as? YearSummary ?: year, canGoEarlier, canGoLater, hasMealsEver),
        streak = streak,
    )

    private class RecordingActions : HistoryActions {
        val calls = mutableListOf<String>()
        override fun onTurnOn() { calls += "turnOn" }
        override fun onSaveCard(cardUid: String) { calls += "save $cardUid" }
        override fun onSelectStudent(id: Long) { calls += "select $id" }
        override fun onDeleteStudent(id: Long) { calls += "delete $id" }
        override fun onSelectMode(mode: PeriodMode) { calls += "mode $mode" }
        override fun onEarlier() { calls += "earlier" }
        override fun onLater() { calls += "later" }
        override fun onOpenMonth(month: YearMonth) { calls += "open $month" }
    }

    private val actions = RecordingActions()

    /** The page, not what turns its month and year sideways, nor a question on top of it, which can scroll too. */
    private val scrollsDown = SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange) and !hasAnyAncestor(isDialog())

    private fun show(state: HistoryUiState) {
        rule.setContent {
            CompositionLocalProvider(LocalPlatformServices provides testPlatform) {
                MenzomatTheme { HistoryScreen(state, actions, today, isReading = false, onOpenSettings = {}) }
            }
        }
    }

    /** As the nav host shows a tab: what it saves is kept while another one is shown. The returned state leaves it. */
    private fun showAsTab(state: HistoryUiState): MutableState<Boolean> {
        val isShown = mutableStateOf(true)
        rule.setContent {
            val savedStates = rememberSaveableStateHolder()
            CompositionLocalProvider(LocalPlatformServices provides testPlatform) {
                MenzomatTheme {
                    if (isShown.value) {
                        savedStates.SaveableStateProvider("history") {
                            HistoryScreen(state, actions, today, isReading = false, onOpenSettings = {})
                        }
                    }
                }
            }
        }
        return isShown
    }

    private fun leaveAndComeBack(isShown: MutableState<Boolean>) {
        isShown.value = false
        rule.waitForIdle()
        isShown.value = true
        rule.waitForIdle()
    }

    private fun tap(text: String) = rule.onNodeWithText(text).performScrollTo().performClick()

    private fun meals(lunch: Int, dinner: Int) =
        "${string(Res.string.meal_times, string(Res.string.meals_lunch), lunch)} · " +
            string(Res.string.meal_times, string(Res.string.meals_dinner), dinner)

    @Test
    fun offWithoutHistoryOffersToTurnItOn() {
        show(HistoryUiState(isLoaded = true))

        rule.onNodeWithText(string(Res.string.history_title)).assertIsDisplayed()
        rule.onNodeWithText(string(Res.string.history_about)).assertIsDisplayed()
        rule.onNodeWithText(string(Res.string.history_privacy)).assertIsDisplayed()
        tap(string(Res.string.history_turn_on))
        assertEquals(listOf("turnOn"), actions.calls)
    }

    @Test
    fun offWithHistoryShowsANoticeThatTurnsItOn() {
        show(state(isOn = false))

        rule.onNodeWithText(string(Res.string.history_off)).assertIsDisplayed()
        rule.onNodeWithText("Ana Anić").assertIsDisplayed()
        tap(string(Res.string.history_turn_on))
        assertEquals(listOf("turnOn"), actions.calls)
    }

    @Test
    fun onWithoutHistoryAsksForACard() {
        show(HistoryUiState(isLoaded = true, isOn = true))

        rule.onNodeWithText(string(Res.string.prompt_title)).assertIsDisplayed()
    }

    @Test
    fun onWithoutHistorySaysThatNfcIsOff() {
        var opened = 0
        rule.setContent {
            CompositionLocalProvider(LocalPlatformServices provides testPlatform) {
                MenzomatTheme {
                    HistoryScreen(
                        HistoryUiState(isLoaded = true, isOn = true), actions, today, isReading = false, onOpenSettings = {},
                        nfcStatus = NfcStatus.Disabled, onOpenNfcSettings = { opened++ },
                    )
                }
            }
        }

        rule.onNodeWithText(string(Res.string.nfc_disabled_title)).assertIsDisplayed()
        rule.onNodeWithText(string(Res.string.prompt_title)).assertDoesNotExist()
        tap(string(Res.string.nfc_disabled_action))
        assertEquals(1, opened)
    }

    @Test
    fun onWithoutHistoryOffersToSaveTheCardOnScreen() {
        show(HistoryUiState(isLoaded = true, isOn = true, unsavedCard = UnsavedCard("04AA", "Ana Anić")))

        rule.onNodeWithText("Ana Anić").assertIsDisplayed()
        tap(string(Res.string.card_save))
        assertEquals(listOf("save 04AA"), actions.calls)
    }

    @Test
    fun anUnsavedCardAboveAHistoryIsOffered() {
        show(state(unsavedCard = UnsavedCard("04AA", "Petar Petrović")))

        rule.onNodeWithText(string(Res.string.history_save_name, "Petar Petrović")).assertIsDisplayed()
        rule.onNodeWithText("Ana Anić").assertIsDisplayed()
        tap(string(Res.string.card_save_confirm))
        assertEquals(listOf("save 04AA"), actions.calls)
    }

    @Test
    fun aHistoryWithoutAnyMealAsksForScans() {
        show(state(summary = month(meals = emptyMap()), hasMealsEver = false))

        rule.onNodeWithText(string(Res.string.history_scan_every_meal)).assertIsDisplayed()
    }

    @Test
    fun anEmptyPeriodSaysSo() {
        show(state(summary = month(meals = emptyMap())))

        rule.onNodeWithText(string(Res.string.history_no_meals)).assertIsDisplayed()
    }

    /** So many days, the current ones up to today and the best ones up to the end of March. */
    private fun streak(current: Int, best: Int, bestEnd: LocalDate = LocalDate(2026, 3, 31)) = MealStreak(
        current = if (current > 0) today.minus(current - 1, DateTimeUnit.DAY)..today else null,
        best = bestEnd.minus(best - 1, DateTimeUnit.DAY)..bestEnd,
    )

    @Test
    fun theMonthShowsTheStreak() {
        show(state(streak = streak(1, 23)))
        rule.onNodeWithText(string(Res.string.history_days_one, 1)).performScrollTo().assertIsDisplayed()
        rule.onNodeWithText(string(Res.string.history_days_other, 23)).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun theYearShowsTheStreak() {
        show(state(summary = year, streak = streak(0, 23)))
        rule.onNodeWithText(string(Res.string.history_days_other, 0)).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun theStreakStaysInAMonthWithoutMeals() {
        show(state(summary = month(meals = emptyMap()), streak = streak(0, 23)))
        rule.onNodeWithText(string(Res.string.history_streak_best)).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun aStreakSaysItsDates() {
        show(state(streak = streak(3, 23)))
        rule.onNodeWithText("${today.minus(2, DateTimeUnit.DAY)} – $today").performScrollTo().assertIsDisplayed()
        rule.onNodeWithText("2026-03-09 – 2026-03-31").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun aStreakOfAnotherYearSaysWhichYear() {
        show(state(streak = streak(0, 23, bestEnd = LocalDate(2025, 3, 31))))
        rule.onNodeWithText("2025-03-09 – 2025-03-31 with the year").performScrollTo().assertIsDisplayed()
    }

    /** At 0 days there are no dates, and the numbers are still on one line. */
    @Test
    fun theStreaksAreLevelWithoutACurrentOne() {
        show(state(streak = streak(0, 23)))
        val current = rule.onNodeWithText(string(Res.string.history_days_other, 0), useUnmergedTree = true).getUnclippedBoundsInRoot()
        val best = rule.onNodeWithText(string(Res.string.history_days_other, 23), useUnmergedTree = true).getUnclippedBoundsInRoot()
        assertEquals(best.top, current.top)
    }

    /** Dates over a year's end are wide: they wrap, and do not push the halves under each other. */
    @Test
    fun longDatesOfAStreakWrap() {
        rule.setContent {
            CompositionLocalProvider(LocalPlatformServices provides testPlatform) {
                MenzomatTheme {
                    Box(Modifier.requiredWidth(360.dp)) {
                        HistoryScreen(state(streak = streak(12, 23, bestEnd = LocalDate(2026, 1, 5))), actions, today, isReading = false, onOpenSettings = {})
                    }
                }
            }
        }
        val current = rule.onNodeWithText(string(Res.string.history_streak), useUnmergedTree = true).getUnclippedBoundsInRoot()
        val best = rule.onNodeWithText(string(Res.string.history_streak_best), useUnmergedTree = true).getUnclippedBoundsInRoot()
        assertEquals(current.top, best.top)
        rule.assertNoWordIsBroken()
    }

    @Test
    fun thereIsNoStreakCardWithoutAStreak() {
        show(state(streak = null))
        rule.onNodeWithText(string(Res.string.history_streak)).assertDoesNotExist()
    }

    /** What is shown can be changed. */
    private fun showStreak(): MutableState<HistoryUiState> {
        val shown = mutableStateOf(state(streak = streak(12, 23)))
        rule.setContent {
            CompositionLocalProvider(LocalPlatformServices provides testPlatform) {
                MenzomatTheme { HistoryScreen(shown.value, actions, today, isReading = false, onOpenSettings = {}) }
            }
        }
        return shown
    }

    private fun placeOfTheStreak() = rule.onNodeWithText(string(Res.string.history_streak)).getUnclippedBoundsInRoot()

    @Test
    fun theStreakIsAboveTheMonthAndTheYear() {
        showStreak()

        val streak = rule.onNodeWithText(string(Res.string.history_days_other, 12)).getUnclippedBoundsInRoot()
        val switch = monthButton().getUnclippedBoundsInRoot()
        assertTrue(streak.bottom <= switch.top, "$streak is not above $switch")
    }

    @Test
    fun theStreakStaysInPlaceWhateverIsShown() {
        val shown = showStreak()
        val atFirst = placeOfTheStreak()
        val undated = MealRecord(LocalDateRange(LocalDate(2026, 12, 3), LocalDate(2026, 12, 5)), MealBalance(0, 2, 0))

        val months = mapOf(
            "of four weeks" to month(month = YearMonth(2027, 2)),
            "of six weeks" to month(month = YearMonth(2026, 11)),
            "with undated meals" to month(undated = listOf(undated)),
            "without meals" to month(meals = emptyMap()),
        )
        months.forEach { (name, month) ->
            shown.value = state(summary = month, streak = streak(12, 23))
            rule.waitForIdle()
            assertEquals(atFirst, placeOfTheStreak(), "a month $name")
        }
        yearButton().performClick()
        rule.waitForIdle()
        assertEquals(atFirst, placeOfTheStreak(), "the year")
    }

    @Test
    fun theStreakStaysInPlaceWhileThePeriodsAreSwiped() {
        showStreak()
        val atRest = placeOfTheStreak()

        rule.onRoot().performTouchInput {
            down(center)
            repeat(4) { moveBy(Offset(-width / 10f, 0f), delayMillis = 50) }
        }

        rule.onNodeWithText("2026-12").assertExists()
        rule.onNodeWithText("2026").assertExists()
        assertEquals(atRest, placeOfTheStreak())
        rule.onRoot().performTouchInput { up() }
    }

    @Test
    fun aDayIsReadOutWithAllItsMeals() {
        show(state())

        val description = string(Res.string.history_description, "2026-12-17", meals(lunch = 1, dinner = 2))
        rule.onNodeWithContentDescription(description).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun aDayIsReadOutWithTheMealsThatWereNotEaten() {
        val december17 = month().let { month ->
            month.copy(days = month.days.map { if (it.date.day == 17) it.copy(notEaten = setOf(Meal.Breakfast)) else it })
        }
        show(state(summary = december17))

        val notEaten = string(Res.string.history_not_eaten, string(Res.string.meals_breakfast))
        val description = string(Res.string.history_description, "2026-12-17", "${meals(lunch = 1, dinner = 2)} · $notEaten")
        rule.onNodeWithContentDescription(description).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun anUndatedRangeIsWrittenOutAndItsDaysAreNotKnown() {
        val range = MealRecord(LocalDateRange(LocalDate(2026, 12, 15), LocalDate(2026, 12, 16)), MealBalance(0, 1, 0))
        show(state(summary = month(meals = emptyMap(), undated = listOf(range))))

        rule.onNodeWithText(string(Res.string.history_undated, "2026-12-15 – 2026-12-16")).performScrollTo().assertIsDisplayed()
        val description = string(Res.string.history_description, "2026-12-15", string(Res.string.history_not_known))
        rule.onNodeWithContentDescription(description).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun theMenuListsTheStudentsAndReportsTheChoice() {
        show(state(students = listOf(ana, marko)))

        tap("Ana Anić")
        rule.onNodeWithText("Marko Marković").performClick()
        assertEquals(listOf("select 2"), actions.calls)
    }

    @Test
    fun withOneStudentThereIsNothingToOpen() {
        show(state())

        rule.onNodeWithText("Ana Anić").assertHasNoClickAction()
    }

    @Test
    fun theTrashAsksBeforeDeleting() {
        show(state())

        rule.onNodeWithContentDescription(string(Res.string.history_delete)).performClick()
        rule.onNodeWithText(string(Res.string.history_delete_title, "Ana Anić")).assertIsDisplayed()
        assertEquals(emptyList<String>(), actions.calls)
        rule.onNodeWithText(string(Res.string.delete_data_confirm)).performClick()
        assertEquals(listOf("delete 1"), actions.calls)
    }

    @Test
    fun thePlaceAndTheQuestionStayWhileTheStateLoadsAnew() {
        val shown = mutableStateOf(state())
        rule.setContent {
            CompositionLocalProvider(LocalPlatformServices provides testPlatform) {
                MenzomatTheme {
                    // Too low for the page, so that it scrolls on any device.
                    Box(Modifier.height(320.dp)) {
                        HistoryScreen(shown.value, actions, today, isReading = false, onOpenSettings = {})
                    }
                }
            }
        }
        fun position() = rule.onNode(scrollsDown).fetchSemanticsNode().config[SemanticsProperties.VerticalScrollAxisRange].value()
        rule.onNode(scrollsDown).performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, 100f) }
        rule.waitForIdle()
        val scrolled = position()
        assertNotEquals(0f, scrolled)
        rule.onNodeWithContentDescription(string(Res.string.history_delete)).performClick()

        shown.value = HistoryUiState()
        rule.onNodeWithText(string(Res.string.history_delete_title, "Ana Anić")).assertIsDisplayed()
        shown.value = state()

        rule.onNodeWithText(string(Res.string.history_delete_title, "Ana Anić")).assertIsDisplayed()
        assertEquals(scrolled, position())
    }

    /** The screen alone at a fixed size, whatever bars the device has. */
    private fun showAtFixedSize(width: Dp = 360.dp, state: () -> HistoryUiState) = rule.setContent {
        CompositionLocalProvider(LocalPlatformServices provides testPlatform) {
            MenzomatTheme {
                Box(Modifier.requiredSize(width, 600.dp).consumeWindowInsets(WindowInsets.safeDrawing)) {
                    HistoryScreen(state(), actions, today, isReading = false, onOpenSettings = {}, Modifier.testTag("screen"))
                }
            }
        }
    }

    @Test
    fun aWidePageHasThePeriodBesideTheStudent() {
        showAtFixedSize(width = 800.dp) { state(streak = streak(12, 23)) }

        val student = rule.onNodeWithText("Ana Anić").getUnclippedBoundsInRoot()
        val streak = placeOfTheStreak()
        val switch = yearButton().getUnclippedBoundsInRoot()
        val period = rule.onNodeWithText("2026-12").getUnclippedBoundsInRoot()
        assertTrue(period.left >= switch.right, "$period is not beside $switch")
        assertTrue(period.top < student.bottom, "$period is under $student")
        assertTrue(student.bottom <= streak.top && streak.bottom <= switch.top, "$student, $streak and $switch are not under each other")
    }

    /** A period beside the student would be narrower there than on any phone. */
    @Test
    fun aPageThatIsNotWideEnoughHasThePeriodUnderTheStudent() {
        showAtFixedSize(width = 640.dp) { state() }

        val switch = yearButton().getUnclippedBoundsInRoot()
        val period = rule.onNodeWithText("2026-12").getUnclippedBoundsInRoot()
        assertTrue(period.top >= switch.bottom, "$period is not under $switch")
    }

    @Test
    fun onAWidePageTheStreakStaysInPlaceWhileThePeriodsAreSwiped() {
        showAtFixedSize(width = 800.dp) { state(streak = streak(12, 23)) }
        val atRest = placeOfTheStreak()

        // On the student, which is not on the pages that turn.
        rule.onNodeWithText("Ana Anić").performTouchInput { swipeLeft() }
        rule.waitForIdle()

        yearButton().assertIsSelected()
        rule.onNodeWithText("2026-12").assertDoesNotExist()
        assertEquals(atRest, placeOfTheStreak())
    }

    private val fullYear = YearSummary(2026, List(12) { MealBalance(it, 10, 20) }, MealBalance(66, 120, 240))

    private fun monthOfTheYear(number: Int): SemanticsNodeInteraction {
        val lunchAndDinner = meals(lunch = 10, dinner = 20)
        val breakfast = string(Res.string.meal_times, string(Res.string.meals_breakfast), number - 1)
        val name = YearMonth(2026, number).toString()
        return rule.onNodeWithContentDescription(
            string(Res.string.history_description, name, if (number == 1) lunchAndDinner else "$breakfast · $lunchAndDinner"),
        )
    }

    @Test
    fun theMonthsOfAYearAreWideEnoughToTap() {
        val width = mutableStateOf(360.dp)
        rule.setContent {
            CompositionLocalProvider(LocalPlatformServices provides testPlatform) {
                MenzomatTheme {
                    Box(Modifier.requiredSize(width.value, 600.dp).consumeWindowInsets(WindowInsets.safeDrawing)) {
                        HistoryScreen(state(summary = fullYear), actions, today, isReading = false, onOpenSettings = {})
                    }
                }
            }
        }

        // What Material asks for does not fit a narrow phone six times next to the labels.
        mapOf(360.dp to 36.dp, 412.dp to 44.dp, 800.dp to 44.dp).forEach { (page, atLeast) ->
            width.value = page
            rule.waitForIdle()
            (1..12).forEach { number ->
                val month = monthOfTheYear(number).getUnclippedBoundsInRoot()
                assertTrue(month.right - month.left >= atLeast, "month $number is ${month.right - month.left} wide on $page")
                assertTrue(month.bottom - month.top >= 48.dp, "month $number is ${month.bottom - month.top} tall on $page")
            }
        }
    }

    @Test
    fun theSecondHalfOfAYearIsUnderTheFirst() {
        showAtFixedSize { state(summary = fullYear) }

        val january = monthOfTheYear(1).getUnclippedBoundsInRoot()
        val june = monthOfTheYear(6).getUnclippedBoundsInRoot()
        val july = monthOfTheYear(7).getUnclippedBoundsInRoot()
        assertEquals(january.top, june.top)
        assertEquals(january.left, july.left)
        assertTrue(july.top >= january.bottom, "$july is not under $january")
    }

    @Test
    fun aHalfOfAYearWithoutMealsIsLeftOut() {
        val shown = mutableStateOf(state(summary = fullYear))
        showAtFixedSize { shown.value }
        val june = monthOfTheYear(6).getUnclippedBoundsInRoot()

        // Only its December has meals.
        shown.value = state(summary = year)
        rule.waitForIdle()

        val description = string(Res.string.history_description, "2026-12", meals(lunch = 1, dinner = 2))
        assertEquals(june, rule.onNodeWithContentDescription(description).getUnclippedBoundsInRoot())
    }

    @Test
    fun theYearSaysHowManyOfEachMeal() {
        showAtFixedSize { state(summary = fullYear) }

        rule.onNodeWithText("${string(Res.string.meals_breakfast)} 66").assertExists()
        rule.onNodeWithText("${string(Res.string.meals_lunch)} 120").assertExists()
        rule.onNodeWithText("${string(Res.string.meals_dinner)} 240").assertExists()
    }

    @Test
    fun whatStandsInForAHistoryIsInTheMiddleOfThePage() {
        showAtFixedSize { HistoryUiState(isLoaded = true, isOn = true) }

        val page = rule.onNodeWithTag("screen").getUnclippedBoundsInRoot()
        val text = rule.onNodeWithText(string(Res.string.prompt_title)).getUnclippedBoundsInRoot()
        // Above the text are a badge of 88dp and a gap; above the page is the top bar.
        val middle = (text.top - 16.dp - 88.dp + text.bottom) / 2
        val expected = (page.top + 64.dp + page.bottom) / 2
        assertEquals(expected.value, middle.value, absoluteTolerance = 1f)
    }

    @Test
    fun theNameIsInLineWithTheTitleAsOnTheCardTab() {
        showAtFixedSize { state() }

        val title = rule.onNodeWithText(string(Res.string.nav_history)).getUnclippedBoundsInRoot()
        val name = rule.onNodeWithText("Ana Anić").getUnclippedBoundsInRoot()
        assertEquals(title.left.value, name.left.value, absoluteTolerance = 1f)
    }

    @Test
    fun theFacultyIsUnderTheNameWithTheIndexAndTheCityUnderIt() {
        val shown = mutableStateOf(state())
        showAtFixedSize { shown.value }

        rule.onNodeWithText("Ana Anić").assertTextEquals("Ana Anić", string(Res.string.faculty_ns_pmf), "209/22 · Novi Sad")

        shown.value = state().copy(selected = ana.copy(faculty = Faculty(77)))
        rule.onNodeWithText("Ana Anić").assertTextEquals("Ana Anić", string(Res.string.faculty_number, 77), "209/22 · Novi Sad")
    }

    @Test
    fun withTheAppInCyrillicSoAreTheNameAndTheCity() {
        val phones = LocaleList.getDefault()
        LocaleList.setDefault(LocaleList.forLanguageTags("sr-Cyrl-RS"))
        try {
            showAtFixedSize { state(students = listOf(ana, marko)) }

            rule.onNodeWithContentDescription("Обриши историју").performClick()
            rule.onNodeWithText("Обрисати историју (Ана Анић)?").assertIsDisplayed()
            rule.onNodeWithText("Откажи").performClick()

            rule.onNodeWithText("Ана Анић").assertTextEquals("Ана Анић", "Природно-математички факултет", "209/22 · Нови Сад").performClick()
            rule.onNodeWithText("Марко Марковић").assertTextEquals("Марко Марковић", "15/23 · Београд")
        } finally {
            LocaleList.setDefault(phones)
        }
    }

    @Test
    fun theCityIsNamedByTheAppAndNotByTheProfile() {
        showAtFixedSize { state().copy(selected = ana.copy(city = ns.copy(name = "Named by the profile"))) }

        val details = "209/22 · ${string(Res.string.profile_ns)}"
        rule.onNodeWithText("Ana Anić").assertTextEquals("Ana Anić", string(Res.string.faculty_ns_pmf), details)
    }

    @Test
    fun monthAndYearHaveTheSameGapAsTheCards() {
        showAtFixedSize { state() }

        val student = rule.onNodeWithText("Ana Anić").getUnclippedBoundsInRoot()
        val month = rule.onNodeWithContentDescription(string(Res.string.history_month)).getUnclippedBoundsInRoot()
        assertEquals(16f, (month.top - student.bottom).value, absoluteTolerance = 1f)
        // As tall as it is drawn: the room a touch target reserves around it would be a larger gap to the eye.
        assertEquals(40f, (month.bottom - month.top).value, absoluteTolerance = 1f)
    }

    @Test
    fun theTopBarIsPlainAgainOnceAShortPageReplacesAScrolledOne() {
        val ranges = (1..10).map { MealRecord(LocalDateRange(LocalDate(2026, 12, it), LocalDate(2026, 12, it + 1)), MealBalance(0, 1, 0)) }
        val shown = mutableStateOf(state(summary = month(undated = ranges)))
        showAtFixedSize { shown.value }
        fun barColor(): Color {
            rule.waitForIdle()
            val screen = rule.onNodeWithTag("screen").captureToImage()
            return screen.toPixelMap()[screen.width / 2, screen.height / 20]
        }
        val plain = barColor()
        rule.onNode(scrollsDown).performTouchInput { swipeUp() }
        assertNotEquals(plain, barColor())

        shown.value = HistoryUiState(isLoaded = true, isOn = true)

        assertEquals(plain, barColor())
    }

    @Test
    fun aLongNameIsNotBrokenInsideAWord() {
        val long = StudentOption(3, "Aleksandra Stojadinović-Petrović", Faculty(4, "ns-pmf"), "1234/2022", ns)
        rule.setContent {
            DeviceConfigurationOverride(DeviceConfigurationOverride.FontScale(2f)) {
                CompositionLocalProvider(LocalPlatformServices provides testPlatform) {
                    MenzomatTheme {
                        Box(Modifier.requiredWidth(360.dp)) {
                            HistoryScreen(state(students = listOf(long, ana)), actions, today, isReading = false, onOpenSettings = {})
                        }
                    }
                }
            }
        }

        rule.assertNoWordIsBroken()
    }

    @Test
    fun theStreakHalvesGoUnderEachOtherWhenLargeTextDoesNotFit() {
        rule.setContent {
            DeviceConfigurationOverride(DeviceConfigurationOverride.FontScale(2f)) {
                CompositionLocalProvider(LocalPlatformServices provides testPlatform) {
                    MenzomatTheme {
                        Box(Modifier.requiredWidth(360.dp)) {
                            HistoryScreen(state(streak = streak(12, 23)), actions, today, isReading = false, onOpenSettings = {})
                        }
                    }
                }
            }
        }

        val current = rule.onNodeWithText(string(Res.string.history_streak)).getUnclippedBoundsInRoot()
        val best = rule.onNodeWithText(string(Res.string.history_streak_best)).getUnclippedBoundsInRoot()
        assertTrue(best.top >= current.bottom, "$best is not under $current")
        assertEquals(current.left, best.left)
        rule.assertNoWordIsBroken()
    }

    @Test
    fun anOpenQuestionSurvivesARotation() {
        val screen = object : LifecycleOwner {
            override val lifecycle = LifecycleRegistry.createUnsafe(this).apply { currentState = Lifecycle.State.RESUMED }
        }
        val restoration = StateRestorationTester(rule)
        restoration.setContent {
            CompositionLocalProvider(LocalPlatformServices provides testPlatform, LocalLifecycleOwner provides screen) {
                MenzomatTheme { HistoryScreen(state(), actions, today, isReading = false, onOpenSettings = {}) }
            }
        }
        rule.onNodeWithContentDescription(string(Res.string.history_delete)).performClick()

        // An activity is no longer resumed, or even started, by the time it saves its state.
        rule.runOnIdle { screen.lifecycle.currentState = Lifecycle.State.CREATED }
        restoration.emulateSavedInstanceStateRestore()

        rule.onNodeWithText(string(Res.string.history_delete_title, "Ana Anić")).assertIsDisplayed()
    }

    @Test
    fun anOpenQuestionIsGoneAfterTheTabWasLeft() {
        val isShown = showAsTab(state())
        rule.onNodeWithContentDescription(string(Res.string.history_delete)).performClick()

        leaveAndComeBack(isShown)

        rule.onNodeWithText(string(Res.string.history_delete_title, "Ana Anić")).assertDoesNotExist()
    }

    @Test
    fun anOpenMenuIsGoneAfterTheTabWasLeft() {
        val isShown = showAsTab(state(students = listOf(ana, marko)))
        tap("Ana Anić")

        leaveAndComeBack(isShown)

        rule.onNodeWithText("Marko Marković").assertDoesNotExist()
    }

    @Test
    fun tappingAMonthOfTheYearOpensIt() {
        show(state(summary = year))

        val description = string(Res.string.history_description, "2026-12", meals(lunch = 1, dinner = 2))
        rule.onNodeWithContentDescription(description).performScrollTo().performClick()
        rule.waitForIdle()
        assertEquals(listOf("open 2026-12", "mode Month"), actions.calls)
        rule.onNodeWithText("2026-12").assertIsDisplayed()
    }

    /** The state comes a moment after the tap. Until then the page would show the month from before. */
    @Test
    fun aTappedMonthOpensOnceItIsTheOneShown() {
        val november = state(summary = year).let { it.copy(monthPeriod = it.monthPeriod?.copy(summary = month().copy(month = YearMonth(2026, 11)))) }
        val shown = mutableStateOf(november)
        rule.setContent {
            CompositionLocalProvider(LocalPlatformServices provides testPlatform) {
                MenzomatTheme { HistoryScreen(shown.value, actions, today, isReading = false, onOpenSettings = {}) }
            }
        }

        val description = string(Res.string.history_description, "2026-12", meals(lunch = 1, dinner = 2))
        rule.onNodeWithContentDescription(description).performScrollTo().performClick()
        rule.waitForIdle()
        yearButton().assertIsSelected()
        rule.onNodeWithText("2026-11").assertDoesNotExist()

        shown.value = state(summary = year)
        rule.waitForIdle()
        monthButton().assertIsSelected()
        rule.onNodeWithText("2026-12").assertIsDisplayed()
    }

    private fun monthButton() = rule.onNodeWithContentDescription(string(Res.string.history_month))
    private fun yearButton() = rule.onNodeWithContentDescription(string(Res.string.history_year))

    /** The History tab beside another one, as in the app. */
    private fun showBesideACard(state: HistoryUiState = state(), cardModifier: @Composable () -> Modifier = { Modifier }) {
        rule.setContent {
            CompositionLocalProvider(LocalPlatformServices provides testPlatform) {
                MenzomatTheme {
                    val tabs = rememberMainTabs()
                    MainNavigation(tabs) { tab ->
                        if (tab == MainTab.Card) {
                            Text("the card", Modifier.fillMaxSize().then(cardModifier()))
                        } else {
                            HistoryScreen(
                                state, actions, today, isReading = false, onOpenSettings = {},
                                isArriving = { tabs.isMoving || tabs.shown != MainTab.History },
                            )
                        }
                    }
                }
            }
        }
    }

    private fun swipeLeft() = rule.onRoot().performTouchInput { swipeLeft() }
    private fun swipeRight() = rule.onRoot().performTouchInput { swipeRight() }

    @Test
    fun swipesGoFromTheCardToTheMonthToTheYearAndBack() {
        showBesideACard()
        rule.onNodeWithText("the card").assertIsDisplayed()

        swipeLeft()
        monthButton().assertIsSelected()
        rule.onNodeWithText("the card").assertDoesNotExist()
        swipeLeft()
        yearButton().assertIsSelected()
        rule.onNodeWithText("2026").assertIsDisplayed()
        rule.onNodeWithText("2026-12").assertDoesNotExist()
        // Nothing comes after the year.
        swipeLeft()
        yearButton().assertIsSelected()

        swipeRight()
        monthButton().assertIsSelected()
        rule.onNodeWithText("the card").assertDoesNotExist()
        swipeRight()
        rule.onNodeWithText("the card").assertIsDisplayed()
        assertEquals(listOf("mode Year", "mode Month"), actions.calls)
    }

    private fun flick(by: Float) = rule.onRoot().performTouchInput {
        swipe(center - Offset(by * width / 2, 0f), center + Offset(by * width / 2, 0f), durationMillis = 100)
    }

    @Test
    fun aFlickPastAnEndDoesNotCostTheNextOne() {
        showBesideACard()
        repeat(3) { round ->
            flick(0.3f)
            rule.onNodeWithText("the card").assertExists("round $round")
            flick(-0.3f)
            monthButton().assertIsSelected()
            flick(-0.3f)
            yearButton().assertIsSelected()
            flick(-0.3f)
            yearButton().assertIsSelected()
            flick(0.3f)
            monthButton().assertIsSelected()
            flick(0.3f)
            rule.onNodeWithText("the card").assertIsDisplayed()
        }
    }

    @Test
    fun aShortFlickIsEnoughEachWay() {
        showBesideACard()

        flick(-0.3f)
        monthButton().assertIsSelected()
        flick(-0.3f)
        yearButton().assertIsSelected()
        flick(0.3f)
        monthButton().assertIsSelected()
        flick(0.3f)
        rule.onNodeWithText("the card").assertIsDisplayed()
    }

    /** The second flick catches the tabs while the first one still moves them. */
    @Test
    fun aQuickFlickBackGoesAllTheWayToTheCard() {
        showBesideACard()
        listOf(50L, 100L, 150L, 200L, 300L).forEach { pause ->
            rule.mainClock.autoAdvance = false
            flick(-0.4f)
            rule.mainClock.advanceTimeBy(pause)
            flick(0.4f)
            rule.mainClock.autoAdvance = true

            rule.onNodeWithText("the card").assertExists("after $pause ms")
            // Stuck between the two, both would be there.
            monthButton().assertDoesNotExist()
        }
    }

    @Test
    fun aSwipeOnTheNameOrTheTopBarGoesToTheYearToo() {
        showBesideACard()
        swipeLeft()

        rule.onNodeWithText("Ana Anić").performTouchInput { swipeLeft(startX = centerX, endX = centerX - 600) }
        yearButton().assertIsSelected()
        rule.onNodeWithContentDescription(string(Res.string.history_delete)).performTouchInput { swipeRight(startX = centerX - 600, endX = centerX) }
        monthButton().assertIsSelected()
        rule.onNodeWithText("the card").assertDoesNotExist()
    }

    @Test
    fun aSwipeFromTheCardComesToTheMonthEvenIfTheYearWasLeft() {
        showBesideACard(state(summary = year))

        swipeLeft()

        monthButton().assertIsSelected()
        assertEquals(listOf("mode Month"), actions.calls)
    }

    /** As the lines of the raw data, which take the drag first and pass on what they do not need. */
    @Test
    fun aSwipeThatStartsOnALineThatScrollsComesToTheMonthToo() {
        showBesideACard(state(summary = year)) { Modifier.horizontalScroll(rememberScrollState()) }

        rule.onNodeWithText("the card").performTouchInput { swipeLeft() }

        monthButton().assertIsSelected()
        assertEquals(listOf("mode Month"), actions.calls)
    }

    @Test
    fun aSwipeLetGoEarlyDoesNotForgetTheYearThatWasLeft() {
        showBesideACard(state(summary = year))

        rule.onRoot().performTouchInput {
            down(center)
            repeat(10) { moveBy(Offset(-width / 50f, 0f), delayMillis = 50) }
            advanceEventTime(500)
            up()
        }
        rule.onNodeWithText("the card").assertIsDisplayed()
        rule.onNodeWithText(string(Res.string.nav_history)).performClick()

        yearButton().assertIsSelected()
        assertEquals(emptyList(), actions.calls)
    }

    @Test
    fun theBarGoesBackToTheYearThatWasLeft() {
        showBesideACard(state(summary = year))

        rule.onNodeWithText(string(Res.string.nav_history)).performClick()

        yearButton().assertIsSelected()
    }

    @Test
    fun withoutAHistoryASwipeGoesBackToTheCard() {
        showBesideACard(HistoryUiState(isLoaded = true))
        swipeLeft()
        rule.onNodeWithText(string(Res.string.history_title)).assertIsDisplayed()

        swipeRight()

        rule.onNodeWithText("the card").assertIsDisplayed()
    }

    @Test
    fun theArrowsAndThePeriodSwitchReport() {
        show(state())

        rule.onNodeWithContentDescription(string(Res.string.history_earlier)).performClick()
        rule.onNodeWithContentDescription(string(Res.string.history_later)).performClick()
        rule.onNodeWithContentDescription(string(Res.string.history_year)).performClick()
        rule.waitForIdle()
        assertEquals(listOf("earlier", "later", "mode Year"), actions.calls)
    }

    @Test
    fun theArrowsStopAtTheLimits() {
        show(state(canGoEarlier = false, canGoLater = false))

        rule.onNodeWithContentDescription(string(Res.string.history_earlier)).assertIsNotEnabled()
        rule.onNodeWithContentDescription(string(Res.string.history_later)).assertIsNotEnabled()
    }

    @Test
    fun theTitleIsAHeading() {
        show(HistoryUiState(isLoaded = true))

        rule.onNode(isHeading() and hasText(string(Res.string.nav_history))).assertIsDisplayed()
    }

    /** The bar of a new read lies over the page: it moves nothing, and is seen wherever the page is scrolled to. */
    @Test
    fun aNewReadShowsItsProgressOverThePage() {
        val isReading = mutableStateOf(false)
        rule.setContent {
            CompositionLocalProvider(LocalPlatformServices provides testPlatform) {
                MenzomatTheme {
                    // Too low for the page, so that it scrolls on any device.
                    Box(Modifier.height(320.dp)) {
                        HistoryScreen(state(), actions, today, isReading.value, onOpenSettings = {})
                    }
                }
            }
        }
        val before = rule.onNodeWithText("Ana Anić").getUnclippedBoundsInRoot()

        isReading.value = true

        assertEquals(before, rule.onNodeWithText("Ana Anić").getUnclippedBoundsInRoot())
        rule.onNode(scrollsDown).performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, 100f) }
        rule.onNode(hasProgressBarRangeInfo(ProgressBarRangeInfo.Indeterminate)).assertIsDisplayed()
    }
}
