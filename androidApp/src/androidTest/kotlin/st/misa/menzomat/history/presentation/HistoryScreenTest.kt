package st.misa.menzomat.history.presentation

import android.content.res.Configuration
import android.os.LocaleList
import android.view.accessibility.AccessibilityNodeInfo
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasProgressBarRangeInfo
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextInputSelection
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.width
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.test.ext.junit.rules.ActivityScenarioRule
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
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
import st.misa.menzomat.history.domain.meals.CountedStart
import st.misa.menzomat.history.domain.meals.DayMeals
import st.misa.menzomat.history.domain.meals.MealStreak
import st.misa.menzomat.history.domain.meals.MonthStart
import st.misa.menzomat.history.domain.meals.MonthSummary
import st.misa.menzomat.history.domain.meals.PeriodSummary
import st.misa.menzomat.history.domain.meals.StreakDays
import st.misa.menzomat.history.domain.meals.UndatedLine
import st.misa.menzomat.history.domain.meals.YearSummary
import st.misa.menzomat.rememberMainTabs
import st.misa.menzomat.shared.resources.Res
import st.misa.menzomat.shared.resources.card_save
import st.misa.menzomat.shared.resources.card_save_confirm
import st.misa.menzomat.shared.resources.delete_data_cancel
import st.misa.menzomat.shared.resources.delete_data_confirm
import st.misa.menzomat.shared.resources.error_dismiss
import st.misa.menzomat.shared.resources.faculty_ns_pmf
import st.misa.menzomat.shared.resources.faculty_number
import st.misa.menzomat.shared.resources.history_about
import st.misa.menzomat.shared.resources.history_calculated
import st.misa.menzomat.shared.resources.history_day_add
import st.misa.menzomat.shared.resources.history_day_not_known
import st.misa.menzomat.shared.resources.history_day_remove
import st.misa.menzomat.shared.resources.history_days_one
import st.misa.menzomat.shared.resources.history_days_other
import st.misa.menzomat.shared.resources.history_delete
import st.misa.menzomat.shared.resources.history_delete_title
import st.misa.menzomat.shared.resources.history_description
import st.misa.menzomat.shared.resources.history_earlier
import st.misa.menzomat.shared.resources.history_entered
import st.misa.menzomat.shared.resources.history_fewer
import st.misa.menzomat.shared.resources.history_later
import st.misa.menzomat.shared.resources.history_month
import st.misa.menzomat.shared.resources.history_more
import st.misa.menzomat.shared.resources.history_no_meals
import st.misa.menzomat.shared.resources.history_not_known
import st.misa.menzomat.shared.resources.history_not_logged
import st.misa.menzomat.shared.resources.history_not_scanned
import st.misa.menzomat.shared.resources.history_note_add
import st.misa.menzomat.shared.resources.history_note_edit
import st.misa.menzomat.shared.resources.history_off
import st.misa.menzomat.shared.resources.history_privacy
import st.misa.menzomat.shared.resources.history_save_name
import st.misa.menzomat.shared.resources.history_scan_every_meal
import st.misa.menzomat.shared.resources.history_scanned
import st.misa.menzomat.shared.resources.history_start_change
import st.misa.menzomat.shared.resources.history_start_enter
import st.misa.menzomat.shared.resources.history_start_notice
import st.misa.menzomat.shared.resources.history_start_question
import st.misa.menzomat.shared.resources.history_streak
import st.misa.menzomat.shared.resources.history_streak_best
import st.misa.menzomat.shared.resources.history_streak_rule
import st.misa.menzomat.shared.resources.history_title
import st.misa.menzomat.shared.resources.history_turn_on
import st.misa.menzomat.shared.resources.history_undated
import st.misa.menzomat.shared.resources.history_undated_count
import st.misa.menzomat.shared.resources.history_use_suggestion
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
        undated: List<UndatedLine> = emptyList(),
        asked: UndatedLine? = null,
        month: YearMonth = december,
    ) = MonthSummary(
        month = month,
        days = month.days.map { date ->
            CalendarDay(
                date,
                DayMeals(scanned = meals[date.day] ?: MealBalance.NONE),
                undated = undated.filter { date in it }.map { it.left }.fold(MealBalance.NONE, MealBalance::plus),
            )
        },
        undated = undated,
        asked = asked,
        total = (meals.values + undated.map { it.left }).fold(MealBalance(0, 0, 0), MealBalance::plus),
    )

    private fun line(first: LocalDate, last: LocalDate, meals: MealBalance, most: MealBalance = meals) =
        UndatedLine(first..last, left = meals, most = most)

    /** A December with meals only on [days]. */
    private fun monthWith(vararg days: CalendarDay): MonthSummary {
        val empty = month(meals = emptyMap())
        return empty.copy(
            days = empty.days.map { day -> days.find { it.date == day.date } ?: day },
            total = days.map { it.meals }.fold(MealBalance.NONE, MealBalance::plus),
        )
    }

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

    /**
     * The meals from before December's first scan, on its 22nd unless [upTo] says otherwise. Without [left] they are
     * still asked about, or the question was closed.
     */
    private fun startLine(left: MealBalance? = null, isClosed: Boolean = false, upTo: LocalDate = LocalDate(2026, 12, 22)): UndatedLine {
        val shown = MealBalance(0, 1, 2)
        val suggested = MealBalance(0, 4, 0)
        val start = MonthStart(december, upTo, shown, emptyMap(), suggested + shown, isCertain = false)
        return UndatedLine(
            days = start.days,
            until = upTo,
            left = left ?: MealBalance.NONE,
            suggested = suggested,
            most = MealBalance(44, 43, 42),
            start = CountedStart(start, left?.plus(shown), isClosed, isAnswered = left != null),
            isAnswered = left != null,
        )
    }

    /** December while the meals before its first scan are asked about. */
    private fun asking(students: List<StudentOption> = listOf(ana), asked: UndatedLine = startLine()) =
        state(summary = month(asked = asked), students = students)

    /** December once that is known: [left] of them, all lunches unless it says otherwise. */
    private fun answered(left: MealBalance = MealBalance(0, 4, 0)) = state(summary = month(undated = listOf(startLine(left))))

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
        override fun onCloseQuestion(studentId: Long, month: YearMonth) { calls += "close $studentId $month" }
        override fun onSetMeals(studentId: Long, day: CalendarDay, meal: Meal, count: Int) {
            calls += "meals $studentId ${day.date} $meal $count"
        }
        override fun onNote(studentId: Long, date: LocalDate, meal: Meal, text: String) {
            calls += "note $studentId $date $meal $text"
        }
        override fun onAnswerUndated(studentId: Long, line: UndatedLine, left: MealBalance) {
            calls += "undated $studentId ${line.days} ${left.breakfast}/${left.lunch}/${left.dinner}"
        }
    }

    private val actions = RecordingActions()

    /** The page, not what turns its month and year sideways, nor a question on top of it, which can scroll too. */
    private val scrollsDown = SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange) and !hasAnyAncestor(isDialog())

    private fun show(state: HistoryUiState) = show { state }

    private fun show(state: () -> HistoryUiState) {
        rule.setContent {
            CompositionLocalProvider(LocalPlatformServices provides testPlatform) {
                MenzomatTheme { HistoryScreen(state(), actions, today, isReading = false, onOpenSettings = {}) }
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

    private val startRange = LocalDate(2026, 12, 1)..LocalDate(2026, 12, 21)

    /** On one line. */
    private val startDays = "1–21\u00A0DEC"

    private fun question(days: String = startDays) = rule.onNodeWithText(string(Res.string.history_start_question, days))
    private fun notice(days: String = startDays) = rule.onNodeWithText(string(Res.string.history_start_notice, days))
    private fun enter() = tap(string(Res.string.history_start_enter))
    private fun save() = rule.onNodeWithText(string(Res.string.card_save_confirm)).performClick()
    private fun fewer(meal: StringResource) = rule.onNodeWithContentDescription(string(Res.string.history_fewer, string(meal)))
    private fun more(meal: StringResource) = rule.onNodeWithContentDescription(string(Res.string.history_more, string(meal)))
    private fun count(meal: StringResource, count: Int) = rule.onNodeWithContentDescription("${string(meal)}: $count")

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
        current = if (current > 0) StreakDays(today.minus(current - 1, DateTimeUnit.DAY)..today, current) else null,
        best = StreakDays(bestEnd.minus(best - 1, DateTimeUnit.DAY)..bestEnd, best),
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
        rule.onNodeWithText("20–22 DEC").performScrollTo().assertIsDisplayed()
        rule.onNodeWithText("9–31 MAR").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun aStreakOfAnotherYearSaysWhichYear() {
        show(state(streak = streak(0, 23, bestEnd = LocalDate(2025, 3, 31))))
        rule.onNodeWithText("9–31 MAR 2025").performScrollTo().assertIsDisplayed()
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
        val undated = line(LocalDate(2026, 12, 3), LocalDate(2026, 12, 5), MealBalance(0, 2, 0))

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
        show(state(summary = month(meals = mapOf(17 to MealBalance(1, 1, 2)))))

        val all = "${string(Res.string.meal_times, string(Res.string.meals_breakfast), 1)} · ${meals(lunch = 1, dinner = 2)}"
        val description = string(Res.string.history_description, "2026-12-17", all)
        rule.onNodeWithContentDescription(description).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun aDayIsReadOutWithTheMealsThatAreNotLogged() {
        show(state())

        val notLogged = string(Res.string.history_not_logged, string(Res.string.meals_breakfast))
        val description = string(Res.string.history_description, "2026-12-17", "${meals(lunch = 1, dinner = 2)} · $notLogged")
        rule.onNodeWithContentDescription(description).performScrollTo().assertIsDisplayed()
    }

    private fun day(day: Int) = LocalDate(2026, 12, day)
    private val lunch = MealBalance(0, 1, 0)
    private val dinner = MealBalance(0, 0, 1)

    /** A day of December that is read out with exactly these [parts]. */
    private fun dayReadAs(day: Int, vararg parts: String) =
        rule.onNodeWithContentDescription(string(Res.string.history_description, day(day).toString(), parts.joinToString(" · ")))

    /** Whatever is said about it. */
    private fun dayNode(day: Int) = rule.onNodeWithContentDescription(day(day).toString(), substring = true)

    private fun notLogged(vararg meals: StringResource) = string(Res.string.history_not_logged, meals.joinToString(", ") { string(it) })
    private fun times(meal: StringResource, count: Int = 1) = string(Res.string.meal_times, string(meal), count)
    private fun noMeals() = string(Res.string.history_no_meals)

    @Test
    fun aDayUpToTodayIsAButton() {
        show(state(summary = monthWith(CalendarDay(day(17), DayMeals(scanned = lunch)))))

        listOf(1, 17, 22).forEach { day ->
            dayNode(day).assertHasClickAction().assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
        }
        dayNode(23).assertDoesNotExist()
        rule.onNodeWithText("23").assertDoesNotExist()
    }

    /** As when the phone's clock is behind the card. */
    @Test
    fun aDayAfterTodayWithMealsIsReadOutAndDoesNothing() {
        show(state(summary = monthWith(CalendarDay(day(23), DayMeals(scanned = lunch)))))

        dayReadAs(23, times(Res.string.meals_lunch), notLogged(Res.string.meals_breakfast, Res.string.meals_dinner)).assertHasNoClickAction()
    }

    @Test
    fun aDayIsReadOutWithWhatTheStudentEntered() {
        show(state(summary = monthWith(CalendarDay(day(15), DayMeals(scanned = lunch, entered = dinner)))))

        val entered = string(Res.string.history_description, string(Res.string.history_entered), string(Res.string.meals_dinner))
        dayReadAs(15, meals(lunch = 1, dinner = 1), entered, notLogged(Res.string.meals_breakfast)).assertExists()
    }

    @Test
    fun aDayIsReadOutAsNotScanned() {
        show(state(summary = monthWith(CalendarDay(day(15), DayMeals(calculated = lunch)))))

        dayReadAs(
            15,
            times(Res.string.meals_lunch),
            notLogged(Res.string.meals_breakfast, Res.string.meals_dinner),
            string(Res.string.history_not_scanned),
        ).assertExists()
    }

    @Test
    fun aDayWithoutMealsSaysSo() {
        show(state())

        dayReadAs(16, noMeals()).assertExists()
    }

    @Test
    fun anUndatedDayIsReadOutAsNotKnown() {
        show(state(summary = monthWith(CalendarDay(day(15), undated = lunch), CalendarDay(day(16), notKnown = setOf(Meal.Dinner)))))

        listOf(15, 16).forEach { dayReadAs(it, string(Res.string.history_not_known)).assertExists() }
        dayReadAs(17, noMeals()).assertExists()
    }

    @Test
    fun theKeyIsOnlyInAMonthWithADayNotScanned() {
        val shown = mutableStateOf(state())
        show { shown.value }
        rule.onNodeWithText(string(Res.string.history_not_scanned)).assertDoesNotExist()

        shown.value = state(summary = monthWith(CalendarDay(day(15), DayMeals(scanned = lunch)), CalendarDay(day(16), DayMeals(entered = dinner))))
        rule.onNodeWithText(string(Res.string.history_not_scanned)).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun anEmptyMonthStillShowsItsDays() {
        show(state(summary = month(meals = emptyMap())))

        rule.onNodeWithText(noMeals()).assertIsDisplayed()
        listOf(1, 22).forEach { dayReadAs(it, noMeals()).performScrollTo().assertIsDisplayed().assertHasClickAction() }
    }

    @Test
    fun aTappedDayIsMarked() {
        show(state())
        fun look() = dayNode(16).performScrollTo().captureToImage().toPixelMap().buffer.toList()
        val before = look()

        dayNode(16).performClick()
        rule.waitForIdle()

        assertNotEquals(before, look())
    }

    @Test
    fun everyDayIsTallEnoughToTapAndAWeekSharesTheWidth() {
        val scale = mutableStateOf(1f)
        rule.setContent {
            DeviceConfigurationOverride(DeviceConfigurationOverride.FontScale(scale.value)) {
                CompositionLocalProvider(LocalPlatformServices provides testPlatform) {
                    MenzomatTheme {
                        Box(Modifier.requiredWidth(360.dp)) {
                            HistoryScreen(state(), actions, today, isReading = false, onOpenSettings = {})
                        }
                    }
                }
            }
        }

        listOf(1f, 2f).forEach {
            scale.value = it
            rule.waitForIdle()
            val days = (1..22).map { day -> dayNode(day).assertHeightIsAtLeast(48.dp).getUnclippedBoundsInRoot() }
            days.forEach { day -> assertEquals(days.first().width.value, day.width.value, absoluteTolerance = 1f) }
        }
    }

    /** The 21st was not scanned. */
    private val scannedSevenTimes = StreakDays(LocalDate(2026, 12, 18)..LocalDate(2026, 12, 25), scanned = 7)

    @Test
    fun aStreakSaysHowManyOfItsDaysWereScanned() {
        show(state(streak = MealStreak(current = null, best = scannedSevenTimes)))

        rule.onNodeWithText(string(Res.string.history_days_other, 7)).assertExists()
        rule.onNodeWithText(string(Res.string.history_days_other, 8)).assertDoesNotExist()
    }

    private val streakRule by lazy { string(Res.string.history_streak_rule) }
    private fun half(label: StringResource) = rule.onNodeWithText(string(label))

    /** Lunches from the 19th to today, and a better streak in March. */
    private fun withStreaks() = state(
        summary = monthWith(*(19..22).map { CalendarDay(day(it), DayMeals(scanned = lunch)) }.toTypedArray()),
        students = listOf(ana, marko),
        streak = streak(4, 23),
    )

    private fun lunchReadAs(day: Int, vararg streaks: String) =
        dayReadAs(day, times(Res.string.meals_lunch), notLogged(Res.string.meals_breakfast, Res.string.meals_dinner), *streaks)

    @Test
    fun aTappedStreakShowsItsRuleAndOpensItsMonth() {
        show(withStreaks())
        rule.onNodeWithText(streakRule).assertDoesNotExist()
        half(Res.string.history_streak).assert(SemanticsMatcher.expectValue(SemanticsProperties.Selected, false))

        half(Res.string.history_streak).performClick()
        rule.waitForIdle()

        half(Res.string.history_streak).assertIsSelected().assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
        rule.onNodeWithText(streakRule).assertIsDisplayed()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite))
        lunchReadAs(19, string(Res.string.history_streak)).assertExists()
        dayReadAs(18, noMeals()).assertExists()
        assertEquals(listOf("open 2026-12"), actions.calls)

        half(Res.string.history_streak).performClick()
        rule.waitForIdle()

        rule.onNodeWithText(streakRule).assertDoesNotExist()
        lunchReadAs(19).assertExists()
        assertEquals(listOf("open 2026-12"), actions.calls)
    }

    @Test
    fun theOtherStreakTakesTheShownOnesPlace() {
        show(withStreaks())
        half(Res.string.history_streak).performClick()

        half(Res.string.history_streak_best).performClick()
        rule.waitForIdle()

        half(Res.string.history_streak_best).assertIsSelected()
        half(Res.string.history_streak).assert(SemanticsMatcher.expectValue(SemanticsProperties.Selected, false))
        lunchReadAs(19).assertExists()
        assertEquals(listOf("open 2026-12", "open 2026-03"), actions.calls)
    }

    @Test
    fun aStreakThatIsCurrentAndBestHasBothNames() {
        val both = StreakDays(day(19)..day(22), scanned = 4)
        show(withStreaks().copy(streak = MealStreak(both, both)))
        val names = arrayOf(string(Res.string.history_streak), string(Res.string.history_streak_best))

        listOf(Res.string.history_streak, Res.string.history_streak_best).forEach {
            half(it).performClick()
            rule.waitForIdle()
            half(it).assertIsSelected()
            lunchReadAs(19, *names).assertExists()
        }
    }

    @Test
    fun withoutACurrentStreakThereIsNothingToShow() {
        val shown = mutableStateOf(withStreaks())
        show { shown.value }
        half(Res.string.history_streak).performClick()

        // As when a day passes while the app is open.
        shown.value = shown.value.copy(streak = streak(0, 23))
        rule.waitForIdle()

        half(Res.string.history_streak).assertIsNotEnabled()
        rule.onNodeWithText(streakRule).assertDoesNotExist()

        // A new one is not shown before it is tapped.
        shown.value = withStreaks()
        rule.waitForIdle()
        rule.onNodeWithText(streakRule).assertDoesNotExist()
    }

    /** The state comes a moment after the tap, as for a month tapped in the year. */
    @Test
    fun aStreakTappedInTheYearOpensItsMonthOnceItIsTheOneShown() {
        val december = withStreaks().copy(mode = PeriodMode.Year)
        val shown = mutableStateOf(december.copy(monthPeriod = december.monthPeriod?.copy(summary = month().copy(month = YearMonth(2026, 11)))))
        show { shown.value }

        // By hand, since the card grows longer than the month is waited for.
        rule.mainClock.autoAdvance = false
        half(Res.string.history_streak).performClick()
        rule.mainClock.advanceTimeBy(100)
        yearButton().assertIsSelected()
        rule.onNodeWithText("2026-11").assertDoesNotExist()

        shown.value = december
        rule.mainClock.autoAdvance = true
        rule.waitForIdle()
        monthButton().assertIsSelected()
        lunchReadAs(19, string(Res.string.history_streak)).assertExists()
    }

    @Test
    fun theOtherStudentStartsWithoutAStreakShown() {
        val shown = mutableStateOf(withStreaks())
        show { shown.value }
        half(Res.string.history_streak).performClick()
        rule.onNodeWithText(streakRule).assertExists()

        shown.value = withStreaks().copy(selected = marko)
        rule.waitForIdle()
        rule.onNodeWithText(streakRule).assertDoesNotExist()
        lunchReadAs(19).assertExists()

        shown.value = withStreaks()
        rule.waitForIdle()
        rule.onNodeWithText(streakRule).assertDoesNotExist()
    }

    @Test
    fun aShownStreakStaysWhileTheStateLoadsAnew() {
        val shown = mutableStateOf(withStreaks())
        show { shown.value }
        half(Res.string.history_streak).performClick()

        shown.value = HistoryUiState()
        rule.waitForIdle()
        shown.value = withStreaks()

        rule.onNodeWithText(streakRule).assertExists()
    }

    @Test
    fun aShownStreakSurvivesARotation() {
        val rotate = showWithRotation(withStreaks())
        half(Res.string.history_streak).performClick()

        rotate()

        rule.onNodeWithText(streakRule).assertExists()
    }

    @Test
    fun aShownStreakIsGoneAfterTheTabWasLeft() {
        val isShown = showAsTab(withStreaks())
        half(Res.string.history_streak).performClick()

        leaveAndComeBack(isShown)

        rule.onNodeWithText(streakRule).assertDoesNotExist()
    }

    // An open day

    /** Two lunches, one scanned and one added, and a calculated dinner. */
    private val fourteenth = CalendarDay(
        day(14),
        DayMeals(scanned = lunch, calculated = dinner, entered = lunch, counted = lunch + dinner, changed = setOf(Meal.Lunch)),
    )

    /** The 14th, the 15th with an undated breakfast, and the 16th with a dinner the student took off. */
    private fun withDays(
        fourteenth: CalendarDay = this.fourteenth,
        students: List<StudentOption> = listOf(ana, marko),
        canGoEarlier: Boolean = true,
    ) = state(
        summary = monthWith(
            fourteenth,
            CalendarDay(day(15), undated = MealBalance(1, 0, 0)),
            CalendarDay(day(16), DayMeals(counted = dinner, changed = setOf(Meal.Dinner)), notes = mapOf(Meal.Dinner to "Beans")),
        ),
        students = students,
        canGoEarlier = canGoEarlier,
    )

    private fun november() = state(summary = month(meals = emptyMap(), month = YearMonth(2026, 11)), students = listOf(ana, marko))

    private val inSheet = hasAnyAncestor(isDialog())
    private fun open(day: Int) {
        dayNode(day).performScrollTo().performClick()
        rule.waitForIdle()
    }
    private fun sheetOf(date: LocalDate) = rule.onNodeWithText("${date.dayOfWeek} $date")
    private fun sheetText(text: String) = rule.onNode(hasText(text) and inSheet)
    private fun arrow(res: StringResource) = rule.onNode(hasContentDescription(string(res)) and inSheet)
    private fun add(meal: StringResource) = rule.onNodeWithContentDescription(string(Res.string.history_day_add, string(meal)))
    private fun remove(meal: StringResource) = rule.onNodeWithContentDescription(string(Res.string.history_day_remove, string(meal)))
    private fun addNote(index: Int = 0) = rule.onAllNodesWithText(string(Res.string.history_note_add))[index].performScrollTo().performClick()
    private fun noteField() = rule.onNode(hasSetTextAction())

    /** Opens the 14th and writes a note for its lunch, without leaving the field. */
    private fun write(note: String = "Bean soup") {
        open(14)
        addNote()
        noteField().performTextInput(note)
        rule.waitForIdle()
        assertEquals(emptyList<String>(), actions.calls)
    }

    @Test
    fun aTapOpensTheDay() {
        show(withDays())

        open(14)

        sheetOf(day(14)).assertIsDisplayed().assert(isHeading())
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite))
        listOf(Res.string.meals_breakfast to 0, Res.string.meals_lunch to 2, Res.string.meals_dinner to 1).forEach { (meal, count) ->
            count(meal, count).assertIsDisplayed().assert(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite))
        }
        assertEquals(emptyList<String>(), actions.calls)
    }

    @Test
    fun aDayOpensInAMonthWithoutMeals() {
        show(state(summary = month(meals = emptyMap()), hasMealsEver = false))

        open(9)
        sheetOf(day(9)).assertIsDisplayed()
        add(Res.string.meals_dinner).performClick()

        assertEquals(listOf("meals 1 2026-12-09 Dinner 1"), actions.calls)
    }

    @Test
    fun aDaySaysWhereItsMealsComeFrom() {
        val undated = string(Res.string.history_undated_count, 1)
        val entered = string(Res.string.history_entered)
        val notKnown = string(Res.string.history_day_not_known)
        show(withDays())

        open(14)
        sheetText("${string(Res.string.history_scanned)} · $entered").assertIsDisplayed()
        sheetText(string(Res.string.history_calculated)).assertIsDisplayed()
        sheetText(undated).assertDoesNotExist()

        arrow(Res.string.history_later).performClick()
        sheetOf(day(15)).assertIsDisplayed()
        sheetText(undated).assertIsDisplayed()

        arrow(Res.string.history_later).performClick()
        sheetText(entered).assertIsDisplayed()
        sheetText(notKnown).assertDoesNotExist()
    }

    /** What the student said comes before what is undated, and that before what is not known. */
    @Test
    fun aMealAtZeroSaysOneThing() {
        val all = Meal.entries.toSet()
        val fifteenth = CalendarDay(day(15), DayMeals(changed = setOf(Meal.Breakfast)), undated = MealBalance(1, 2, 0), notKnown = all)
        show(state(summary = monthWith(fifteenth)))

        open(15)

        sheetText(string(Res.string.history_entered)).assertIsDisplayed()
        sheetText(string(Res.string.history_undated_count, 2)).assertIsDisplayed()
        sheetText(string(Res.string.history_undated_count, 1)).assertDoesNotExist()
        sheetText(string(Res.string.history_day_not_known)).assertIsDisplayed()
    }

    @Test
    fun scannedMealsCanNotBeTakenOff() {
        show(withDays())
        open(14)

        add(Res.string.meals_lunch).assertIsNotEnabled()
        remove(Res.string.meals_lunch).performClick()

        count(Res.string.meals_lunch, 1).assertExists()
        remove(Res.string.meals_lunch).assertIsNotEnabled()
        add(Res.string.meals_lunch).assertIsEnabled()
        remove(Res.string.meals_breakfast).assertIsNotEnabled()
        assertEquals(listOf("meals 1 2026-12-14 Lunch 1"), actions.calls)
    }

    @Test
    fun twoQuickTapsAddTwo() {
        show(withDays())
        open(16)

        // Before anything is drawn anew, let alone stored.
        rule.mainClock.autoAdvance = false
        repeat(2) { add(Res.string.meals_dinner).performClick() }
        rule.mainClock.autoAdvance = true

        count(Res.string.meals_dinner, 2).assertExists()
        add(Res.string.meals_dinner).assertIsNotEnabled()
        assertEquals(listOf("meals 1 2026-12-16 Dinner 1", "meals 1 2026-12-16 Dinner 2"), actions.calls)
    }

    /** As the app can count them from the card. */
    @Test
    fun moreThanTwoOfAMealGoDownOneAtATime() {
        show(state(summary = monthWith(CalendarDay(day(15), DayMeals(calculated = MealBalance(0, 0, 4))))))
        open(15)

        count(Res.string.meals_dinner, 4).assertExists()
        add(Res.string.meals_dinner).assertIsNotEnabled()
        repeat(2) { remove(Res.string.meals_dinner).performClick() }

        assertEquals(listOf("meals 1 2026-12-15 Dinner 3", "meals 1 2026-12-15 Dinner 2"), actions.calls)
        add(Res.string.meals_dinner).assertIsNotEnabled()
    }

    @Test
    fun theCountFollowsTheDay() {
        val shown = mutableStateOf(withDays())
        show { shown.value }
        open(14)
        remove(Res.string.meals_dinner).performClick()
        count(Res.string.meals_dinner, 0).assertExists()

        // Scanned meanwhile.
        shown.value = withDays(fourteenth.copy(sources = DayMeals(scanned = lunch + dinner + dinner)))

        count(Res.string.meals_dinner, 2).assertExists()
        count(Res.string.meals_lunch, 1).assertExists()
    }

    @Test
    fun aNoteIsOnlyThereWithAMeal() {
        show(withDays())

        open(14)
        rule.onAllNodesWithText(string(Res.string.history_note_add)).assertCountEquals(2)

        repeat(2) { arrow(Res.string.history_later).performClick() }
        sheetOf(day(16)).assertIsDisplayed()
        rule.onNodeWithText(string(Res.string.history_note_add)).assertDoesNotExist()
        rule.onNodeWithText("Beans").assertDoesNotExist()
    }

    /** What Android is told about [node], or null when it is left out. */
    private fun toldToAndroid(node: SemanticsNode): AccessibilityNodeInfo? = rule.runOnUiThread {
        (node.root as ViewRootForTest).view.accessibilityNodeProvider.createAccessibilityNodeInfo(node.id)
    }

    private fun SemanticsNode.withDescendants(): List<SemanticsNode> = listOf(this) + children.flatMap { it.withDescendants() }

    /** Compose tells Android only the written text of a node that can be edited, so the name needs a node of its own. */
    @Test
    fun aScreenReaderIsToldWhatTheNoteFieldIsFor() {
        show(withDays(fourteenth.copy(notes = mapOf(Meal.Lunch to "Bean soup"))))
        val name = string(Res.string.history_note_edit, string(Res.string.meals_lunch))
        open(14)
        tap("Bean soup")
        val field = rule.onNode(hasSetTextAction(), useUnmergedTree = true).fetchSemanticsNode()

        val told = field.withDescendants().mapNotNull(::toldToAndroid)

        assertEquals("android.widget.EditText", told.first().className.toString())
        assertEquals("Bean soup", told.first().text.toString())
        assertTrue(told.any { it.text?.toString() == name && it.isVisibleToUser }, "$told")
    }

    @Test
    fun aNoteCanBeChangedAndCleared() {
        val shown = mutableStateOf(withDays(fourteenth.copy(notes = mapOf(Meal.Lunch to "Bean soup"))))
        show { shown.value }
        open(14)
        val label = string(Res.string.history_note_edit, string(Res.string.meals_lunch))
        assertEquals(label, rule.onNodeWithText("Bean soup").fetchSemanticsNode().config[SemanticsActions.OnClick].label)

        rule.onNodeWithText("Bean soup").performClick()
        noteField().assertIsFocused().assert(hasText(label)).performTextInput(", bread")
        // Another note takes the focus.
        addNote()
        rule.waitForIdle()
        assertEquals(listOf("note 1 2026-12-14 Lunch Bean soup, bread"), actions.calls)
        noteField().assertIsFocused().assert(hasText(string(Res.string.history_note_edit, string(Res.string.meals_dinner))))

        // It shows what was written before it is stored.
        rule.onNodeWithText("Bean soup, bread").performClick()
        noteField().performTextClearance()
        addNote()
        rule.waitForIdle()
        assertEquals("note 1 2026-12-14 Lunch ", actions.calls.last())
        assertEquals(2, actions.calls.size)
    }

    @Test
    fun aNoteThatDidNotChangeIsNotSaved() {
        show(withDays(fourteenth.copy(notes = mapOf(Meal.Lunch to "Bean soup"))))
        open(14)
        rule.onNodeWithText("Bean soup").performClick()
        noteField().performTextInput(" ")

        arrow(Res.string.history_later).performClick()
        rule.waitForIdle()

        assertEquals(emptyList<String>(), actions.calls)
    }

    @Test
    fun aTapBesideTheFieldLeavesIt() {
        show(withDays())
        write()

        sheetText(string(Res.string.meals_breakfast)).performClick()
        rule.waitForIdle()

        noteField().assertDoesNotExist()
        rule.onNodeWithText("Bean soup").assertIsDisplayed()
        assertEquals(listOf("note 1 2026-12-14 Lunch Bean soup"), actions.calls)
    }

    @Test
    fun aTapOnTheTitleOrUnderTheMealsLeavesTheFieldToo() {
        show(withDays())
        write()

        sheetOf(day(14)).performTouchInput { click() }
        rule.waitForIdle()
        noteField().assertDoesNotExist()
        assertEquals(listOf("note 1 2026-12-14 Lunch Bean soup"), actions.calls)

        rule.onNodeWithText("Bean soup").performClick()
        noteField().assertExists()
        rule.onNode(hasScrollAction() and inSheet).performTouchInput { click(Offset(centerX, bottom - 2)) }
        rule.waitForIdle()
        noteField().assertDoesNotExist()
        assertEquals(1, actions.calls.size)
    }

    @Test
    fun aTapBesideSaveInItsBoxKeepsTheFieldOpen() {
        show(withDays())
        write()

        val save = rule.onNodeWithText(string(Res.string.card_save_confirm)).assertIsDisplayed().assertIsEnabled()
        save.performTouchInput { click(Offset(-40f, centerY)) }
        rule.waitForIdle()

        noteField().assertIsFocused()
        assertEquals(emptyList<String>(), actions.calls)
    }

    @Test
    fun saveKeepsTheNoteAndClosesTheField() {
        show(withDays())
        open(14)
        rule.onNodeWithText(string(Res.string.card_save_confirm)).assertDoesNotExist()
        addNote()
        noteField().performTextInput("Bean soup")

        save()
        rule.waitForIdle()

        noteField().assertDoesNotExist()
        rule.onNodeWithText(string(Res.string.card_save_confirm)).assertDoesNotExist()
        sheetOf(day(14)).assertIsDisplayed()
        rule.onNodeWithText("Bean soup").assertIsDisplayed()
        assertEquals(listOf("note 1 2026-12-14 Lunch Bean soup"), actions.calls)

        // Without a change it only closes the field.
        rule.onNodeWithText("Bean soup").performClick()
        save()
        rule.waitForIdle()
        noteField().assertDoesNotExist()
        assertEquals(1, actions.calls.size)
    }

    @Test
    fun aNoteTakesTwoHundredCharactersAndNeverLosesItsEnd() {
        show(withDays())
        open(14)
        addNote()

        noteField().performTextInput("a".repeat(150))
        noteField().performTextInput("b".repeat(80))
        val full = "a".repeat(150) + "b".repeat(50)
        noteField().assert(hasText(full))
        // In a full note there is no room for more, whatever comes after it.
        noteField().performTextInputSelection(TextRange(10))
        noteField().performTextInput("c")

        arrow(Res.string.history_later).performClick()
        rule.waitForIdle()
        assertEquals(listOf("note 1 2026-12-14 Lunch $full"), actions.calls)
    }

    @Test
    fun aNoteStaysOnItsDay() {
        show(withDays())
        write()

        arrow(Res.string.history_earlier).performClick()
        rule.waitForIdle()

        sheetOf(day(13)).assertIsDisplayed()
        noteField().assertDoesNotExist()
        assertEquals(listOf("note 1 2026-12-14 Lunch Bean soup"), actions.calls)
    }

    @Test
    fun aNoteWhoseMealIsTakenOffIsSaved() {
        val shown = mutableStateOf(withDays())
        show { shown.value }
        write()

        shown.value = withDays(fourteenth.copy(sources = DayMeals(changed = setOf(Meal.Lunch))))
        rule.waitForIdle()
        noteField().assertDoesNotExist()
        assertEquals(listOf("note 1 2026-12-14 Lunch Bean soup"), actions.calls)

        // Not as a field again.
        shown.value = withDays(fourteenth.copy(notes = mapOf(Meal.Lunch to "Bean soup")))
        rule.waitForIdle()
        noteField().assertDoesNotExist()
        rule.onNodeWithText("Bean soup").assertExists()
    }

    @Test
    fun aNoteIsSavedWhenTheSheetCloses() {
        show(withDays())
        write()

        rule.onNode(SemanticsMatcher.keyIsDefined(SemanticsActions.Dismiss) and inSheet).performSemanticsAction(SemanticsActions.Dismiss)
        rule.waitForIdle()

        sheetOf(day(14)).assertDoesNotExist()
        assertEquals(listOf("note 1 2026-12-14 Lunch Bean soup"), actions.calls)
    }

    @Test
    fun aNoteIsSavedWhenTheTabIsLeft() {
        val isShown = showAsTab(withDays())
        write()

        leaveAndComeBack(isShown)

        sheetOf(day(14)).assertDoesNotExist()
        assertEquals(listOf("note 1 2026-12-14 Lunch Bean soup"), actions.calls)
        open(14)
        noteField().assertDoesNotExist()
    }

    @Test
    fun aNoteIsSavedWhenTheAppIsLeft() {
        show(withDays())
        write()
        val scenario = ((rule as AndroidComposeTestRule<*, *>).activityRule as ActivityScenarioRule<*>).scenario

        scenario.moveToState(Lifecycle.State.CREATED)
        assertEquals(listOf("note 1 2026-12-14 Lunch Bean soup"), actions.calls)

        scenario.moveToState(Lifecycle.State.RESUMED)
        rule.waitForIdle()
        noteField().assert(hasText("Bean soup"))
        assertEquals(1, actions.calls.size)
    }

    /** The question can be answered only after the note was saved, so it is deleted with the rest. */
    @Test
    fun theTrashClosesTheDayBeforeItAsks() {
        show(withDays())
        write()

        rule.onNodeWithContentDescription(string(Res.string.history_delete)).performClick()
        rule.waitForIdle()

        sheetOf(day(14)).assertDoesNotExist()
        assertEquals(listOf("note 1 2026-12-14 Lunch Bean soup"), actions.calls)
        rule.onNodeWithText(string(Res.string.delete_data_confirm)).performClick()
        rule.waitForIdle()
        assertEquals(listOf("note 1 2026-12-14 Lunch Bean soup", "delete 1"), actions.calls)
    }

    @Test
    fun theArrowsStopAtTheEnds() {
        val shown = mutableStateOf(withDays(canGoEarlier = false))
        show { shown.value }

        open(1)
        arrow(Res.string.history_earlier).assertIsNotEnabled()
        arrow(Res.string.history_later).assertIsEnabled().performClick()
        sheetOf(day(2)).assertIsDisplayed()
        arrow(Res.string.history_earlier).assertIsEnabled()
        repeat(20) { arrow(Res.string.history_later).performClick() }
        sheetOf(today).assertIsDisplayed()
        arrow(Res.string.history_later).assertIsNotEnabled()
        assertEquals(emptyList<String>(), actions.calls)
    }

    /** The state comes a moment after the tap. Until then the day from before stays. */
    @Test
    fun anArrowOverAMonthsEndOpensTheMonth() {
        val shown = mutableStateOf(withDays())
        show { shown.value }
        open(1)

        arrow(Res.string.history_earlier).performClick()
        rule.waitForIdle()
        assertEquals(listOf("open 2026-11"), actions.calls)
        sheetOf(day(1)).assertIsDisplayed()

        shown.value = november()
        rule.waitForIdle()
        sheetOf(LocalDate(2026, 11, 30)).assertIsDisplayed()

        arrow(Res.string.history_later).performClick()
        rule.waitForIdle()
        assertEquals(listOf("open 2026-11", "open 2026-12"), actions.calls)
    }

    /** A scan goes back to the current month. */
    @Test
    fun theMonthOfAnOpenDayComesBackAfterAScan() {
        val shown = mutableStateOf(november())
        show { shown.value }
        rule.onNodeWithContentDescription("2026-11-10", substring = true).performScrollTo().performClick()
        rule.waitForIdle()

        shown.value = withDays()
        rule.waitForIdle()

        assertEquals(listOf("open 2026-11"), actions.calls)
        sheetOf(LocalDate(2026, 11, 10)).assertIsDisplayed()
    }

    @Test
    fun anotherStudentClosesTheDay() {
        val shown = mutableStateOf(withDays())
        show { shown.value }
        write()

        shown.value = withDays(students = listOf(marko, ana))
        rule.waitForIdle()
        sheetOf(day(14)).assertDoesNotExist()
        assertEquals(listOf("note 1 2026-12-14 Lunch Bean soup"), actions.calls)

        shown.value = withDays()
        rule.waitForIdle()
        sheetOf(day(14)).assertDoesNotExist()
    }

    @Test
    fun anOpenDayStaysWhileTheStateLoadsAnew() {
        val shown = mutableStateOf(withDays())
        show { shown.value }
        write()

        shown.value = HistoryUiState()
        rule.waitForIdle()
        noteField().assert(hasText("Bean soup"))
        shown.value = withDays()

        sheetOf(day(14)).assertIsDisplayed()
        noteField().assert(hasText("Bean soup"))
        assertEquals(emptyList<String>(), actions.calls)
    }

    @Test
    fun anOpenDaySurvivesARotation() {
        val rotate = showWithRotation(withDays())
        write()

        rotate()

        sheetOf(day(14)).assertIsDisplayed()
        noteField().assert(hasText("Bean soup")).performTextInput(", bread")
        arrow(Res.string.history_later).performClick()
        rule.waitForIdle()
        assertEquals("note 1 2026-12-14 Lunch Bean soup, bread", actions.calls.last())
    }

    @Test
    fun anOpenDayIsGoneAfterTheTabWasLeft() {
        val isShown = showAsTab(withDays())
        open(14)

        leaveAndComeBack(isShown)

        sheetOf(day(14)).assertDoesNotExist()
    }

    /** With the longest names and sources. */
    @Test
    fun aDayFitsWithLargeText() {
        rule.setContent {
            val resources = LocalView.current.context.resources
            @Suppress("DEPRECATION")
            remember { resources.updateConfiguration(Configuration(resources.configuration).apply { fontScale = 2f }, resources.displayMetrics) }
            CompositionLocalProvider(LocalPlatformServices provides testPlatform) {
                MenzomatTheme { HistoryScreen(withDays(), actions, today, isReading = false, onOpenSettings = {}) }
            }
        }
        open(14)

        rule.assertNoWordIsBroken()
        listOf(Res.string.meals_breakfast, Res.string.meals_lunch, Res.string.meals_dinner).forEach {
            remove(it).performScrollTo().assertIsDisplayed().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
            add(it).assertIsDisplayed()
        }
    }

    @Test
    fun anUndatedRangeIsWrittenOut() {
        val range = line(LocalDate(2026, 12, 15), LocalDate(2026, 12, 16), MealBalance(0, 1, 0))
        show(state(summary = month(meals = emptyMap(), undated = listOf(range))))

        rule.onNodeWithText(string(Res.string.history_undated, "15–16\u00A0DEC")).performScrollTo().assertIsDisplayed()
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
        val ranges = (1..10).map { line(LocalDate(2026, 12, it), LocalDate(2026, 12, it + 1), MealBalance(0, 1, 0)) }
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

    /** Returns what rotates the phone. */
    private fun showWithRotation(state: HistoryUiState): () -> Unit {
        val screen = object : LifecycleOwner {
            override val lifecycle = LifecycleRegistry.createUnsafe(this).apply { currentState = Lifecycle.State.RESUMED }
        }
        val restoration = StateRestorationTester(rule)
        restoration.setContent {
            CompositionLocalProvider(LocalPlatformServices provides testPlatform, LocalLifecycleOwner provides screen) {
                MenzomatTheme { HistoryScreen(state, actions, today, isReading = false, onOpenSettings = {}) }
            }
        }
        return {
            // An activity is no longer resumed, or even started, by the time it saves its state.
            rule.runOnIdle { screen.lifecycle.currentState = Lifecycle.State.CREATED }
            restoration.emulateSavedInstanceStateRestore()
        }
    }

    @Test
    fun anOpenQuestionSurvivesARotation() {
        val rotate = showWithRotation(state())
        rule.onNodeWithContentDescription(string(Res.string.history_delete)).performClick()

        rotate()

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
    fun aMonthWithAQuestionOffersToEnterIt() {
        show(asking())

        notice().assertIsDisplayed()
        question().assertDoesNotExist()
        enter()
        question().assertIsDisplayed()
        assertEquals(emptyList<String>(), actions.calls)
    }

    @Test
    fun closingTheQuestionSaysSo() {
        show(asking())

        rule.onNodeWithContentDescription(string(Res.string.error_dismiss)).performClick()
        assertEquals(listOf("close 1 2026-12"), actions.calls)
    }

    @Test
    fun aMonthWithoutAnOpenQuestionHasNoNotice() {
        val shown = mutableStateOf(state())
        show { shown.value }
        rule.onNodeWithText(string(Res.string.history_start_enter)).assertDoesNotExist()

        shown.value = answered()
        rule.onNodeWithText(string(Res.string.history_start_enter)).assertDoesNotExist()
        notice().assertDoesNotExist()
    }

    @Test
    fun aStartOnTheFirstNamesOneDay() {
        show(asking(asked = startLine(upTo = LocalDate(2026, 12, 1))))

        notice("2026-\u200B12-\u200B01").assertIsDisplayed()
        enter()
        question("2026-12-01").assertIsDisplayed()
    }

    /** What the last transaction shows is in the month already, so asking for it too would look like some too many. */
    @Test
    fun theNoticeStartsFromTheSuggestion() {
        show(asking())

        enter()
        count(Res.string.meals_breakfast, 0).assertIsDisplayed()
        count(Res.string.meals_lunch, 4).assertIsDisplayed()
        count(Res.string.meals_dinner, 0).assertIsDisplayed()
        save()
        assertEquals(listOf("undated 1 $startRange 0/4/0"), actions.calls)
        question().assertDoesNotExist()
    }

    @Test
    fun aMealIsReadWithItsNumberAndItsChangesAreAnnounced() {
        show(asking())
        enter()

        count(Res.string.meals_lunch, 4)
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite))
            .assertHasNoClickAction()
        listOf(fewer(Res.string.meals_lunch), more(Res.string.meals_lunch)).forEach {
            it.assertHasClickAction().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
        }
    }

    @Test
    fun cancellingKeepsTheNotice() {
        show(asking())
        enter()
        more(Res.string.meals_lunch).performClick()

        rule.onNodeWithText(string(Res.string.delete_data_cancel)).performClick()

        question().assertDoesNotExist()
        notice().assertIsDisplayed()
        assertEquals(emptyList<String>(), actions.calls)
        // What was picked is not kept.
        enter()
        count(Res.string.meals_lunch, 4).assertIsDisplayed()
    }

    private val laterRange = LocalDate(2026, 12, 23)..LocalDate(2026, 12, 25)
    private val laterDays = "23–25\u00A0DEC"

    /** Two undated lunches after December's first scan, of [most] that can be. */
    private fun laterLine(most: MealBalance = MealBalance(6, 6, 6), left: MealBalance = MealBalance(0, 2, 0)) =
        line(laterRange.start, laterRange.endInclusive, left, most)

    private fun undatedLine(days: String = startDays) = rule.onNodeWithText(string(Res.string.history_undated, days))
    private fun tapTheUndatedLine(days: String = startDays) = undatedLine(days).performScrollTo().performClick()
    private fun suggestion() = rule.onNodeWithText(string(Res.string.history_use_suggestion))

    /** One button to a screen reader, which says what a tap does. */
    private fun SemanticsNodeInteraction.assertOpensAQuestion(label: StringResource) {
        performScrollTo().assertHeightIsAtLeast(48.dp).assertHasClickAction()
        val semantics = fetchSemanticsNode().config
        assertEquals(string(label), semantics[SemanticsActions.OnClick].label)
        assertEquals(Role.Button, semantics[SemanticsProperties.Role])
    }

    @Test
    fun everyUndatedLineOpensItsQuestion() {
        show(state(summary = month(undated = listOf(startLine(MealBalance(0, 14, 0)), laterLine()))))

        undatedLine().assertOpensAQuestion(Res.string.history_start_change)
        undatedLine().assert(hasText(string(Res.string.meal_times, string(Res.string.meals_lunch), 14)))
        undatedLine(laterDays).assertOpensAQuestion(Res.string.history_start_change)

        tapTheUndatedLine()
        question().assertIsDisplayed()
        count(Res.string.meals_lunch, 14).assertIsDisplayed()
        // An unchanged number is an answer too.
        save()

        tapTheUndatedLine(laterDays)
        question(laterDays).assertIsDisplayed()
        count(Res.string.meals_lunch, 2).assertIsDisplayed()
        more(Res.string.meals_lunch).performClick()
        more(Res.string.meals_dinner).performClick()
        save()
        question(laterDays).assertDoesNotExist()

        assertEquals(listOf("undated 1 $startRange 0/14/0", "undated 1 $laterRange 0/3/1"), actions.calls)
    }

    @Test
    fun theQuestionGoesOneByOneUpToTheMost() {
        show(state(summary = month(undated = listOf(laterLine(most = MealBalance(0, 2, 0), left = MealBalance(0, 1, 0))))))
        tapTheUndatedLine(laterDays)

        more(Res.string.meals_lunch).performClick()
        count(Res.string.meals_lunch, 2).assertIsDisplayed()
        more(Res.string.meals_lunch).assertIsNotEnabled()
        for (other in listOf(Res.string.meals_breakfast, Res.string.meals_dinner)) {
            more(other).assertIsNotEnabled()
            fewer(other).assertIsNotEnabled()
        }

        fewer(Res.string.meals_lunch).performClick()
        count(Res.string.meals_lunch, 1).assertIsDisplayed()
        fewer(Res.string.meals_lunch).performClick()
        count(Res.string.meals_lunch, 0).assertIsDisplayed()
        fewer(Res.string.meals_lunch).assertIsNotEnabled()
    }

    @Test
    fun theSuggestionCanBeBroughtBack() {
        val changed = laterLine().copy(suggested = MealBalance(1, 4, 0), isAnswered = true)
        show(state(summary = month(undated = listOf(changed))))
        tapTheUndatedLine(laterDays)

        suggestion().assertIsEnabled().performClick()

        count(Res.string.meals_breakfast, 1).assertIsDisplayed()
        count(Res.string.meals_lunch, 4).assertIsDisplayed()
        suggestion().assertIsNotEnabled()
        more(Res.string.meals_dinner).performClick()
        suggestion().assertIsEnabled().performClick()
        save()
        assertEquals(listOf("undated 1 $laterRange 1/4/0"), actions.calls)
    }

    /** Someone who paid for others too has more of a meal than two a day. */
    @Test
    fun aNumberOverTheMostStaysUntilItIsChanged() {
        show(state(summary = month(undated = listOf(laterLine(most = MealBalance(6, 6, 6), left = MealBalance(0, 8, 0))))))
        tapTheUndatedLine(laterDays)

        count(Res.string.meals_lunch, 8).assertIsDisplayed()
        more(Res.string.meals_lunch).assertIsNotEnabled()
        suggestion().assertIsNotEnabled()
        fewer(Res.string.meals_lunch).performClick()
        count(Res.string.meals_lunch, 7).assertIsDisplayed()
        save()
        assertEquals(listOf("undated 1 $laterRange 0/7/0"), actions.calls)
    }

    @Test
    fun aLineWithNothingLeftCanBeOpened() {
        val none = laterLine(left = MealBalance.NONE).copy(suggested = MealBalance(0, 2, 0), isAnswered = true)
        show(state(summary = month(undated = listOf(none))))

        undatedLine(laterDays).assertDoesNotExist()
        notice(laterDays).assertOpensAQuestion(Res.string.history_start_enter)
        notice(laterDays).performClick()
        count(Res.string.meals_lunch, 0).assertIsDisplayed()
        more(Res.string.meals_lunch).performClick()
        save()
        assertEquals(listOf("undated 1 $laterRange 0/1/0"), actions.calls)
    }

    @Test
    fun anAnswerOfNoneCanBeChanged() {
        show(answered(left = MealBalance.NONE))

        notice().performScrollTo().performClick()
        count(Res.string.meals_lunch, 0).assertIsDisplayed()
        suggestion().performClick()
        count(Res.string.meals_lunch, 4).assertIsDisplayed()
    }

    /** Nothing was entered, so it starts from the suggestion as the notice does. */
    private fun assertRowOpensTheQuestion() {
        rule.onNodeWithText(string(Res.string.history_start_enter)).assertDoesNotExist()
        notice().assertOpensAQuestion(Res.string.history_start_enter)
        notice().performClick()
        question().assertIsDisplayed()
        save()
        assertEquals(listOf("undated 1 $startRange 0/4/0"), actions.calls)
    }

    @Test
    fun aClosedQuestionCanBeOpenedAgain() {
        show(state(summary = month(undated = listOf(startLine(isClosed = true)))))

        assertRowOpensTheQuestion()
    }

    @Test
    fun aClosedQuestionCanBeOpenedAgainInAMonthWithoutMeals() {
        show(state(summary = month(meals = emptyMap(), undated = listOf(startLine(isClosed = true)))))

        rule.onNodeWithText(string(Res.string.history_no_meals)).assertIsDisplayed()
        assertRowOpensTheQuestion()
    }

    @Test
    fun theYearDoesNotAsk() {
        show(asking().copy(mode = PeriodMode.Year))

        rule.onNodeWithText("2026").assertIsDisplayed()
        notice().assertDoesNotExist()
    }

    /** Opens the question, picks something else, shows [other], and comes back to what was asked about. */
    private fun assertCloses(other: HistoryUiState) {
        val asking = asking(students = listOf(ana, marko))
        val shown = mutableStateOf(asking)
        show { shown.value }
        enter()
        more(Res.string.meals_lunch).performClick()

        shown.value = other
        question().assertDoesNotExist()
        rule.onNodeWithText(string(Res.string.card_save_confirm)).assertDoesNotExist()

        shown.value = asking
        question().assertDoesNotExist()
        assertEquals(emptyList<String>(), actions.calls)
    }

    @Test
    fun anotherStudentClosesTheQuestion() = assertCloses(asking(students = listOf(marko, ana)))

    @Test
    fun anotherMonthClosesTheQuestion() =
        assertCloses(state(summary = month(undated = listOf(laterLine()), month = YearMonth(2026, 11))))

    @Test
    fun aLineThatIsGoneClosesTheQuestion() = assertCloses(state(summary = month(undated = listOf(laterLine()))))

    /** Such a line is in both months, so it is still the one asked about. */
    @Test
    fun aQuestionOverAMonthsEndStaysOpenInTheOtherMonth() {
        val days = LocalDate(2026, 11, 28)..LocalDate(2026, 12, 3)
        val line = line(days.start, days.endInclusive, MealBalance(0, 2, 0), most = MealBalance(6, 6, 6))
        val shown = mutableStateOf(state(summary = month(undated = listOf(line))))
        show { shown.value }
        tapTheUndatedLine("${days.start} – ${days.endInclusive}")
        more(Res.string.meals_lunch).performClick()

        shown.value = state(summary = month(meals = emptyMap(), undated = listOf(line), month = YearMonth(2026, 11)))

        question("${days.start} – ${days.endInclusive}").assertIsDisplayed()
        count(Res.string.meals_lunch, 3).assertIsDisplayed()
        save()
        assertEquals(listOf("undated 1 $days 0/3/0"), actions.calls)
    }

    @Test
    fun theQuestionAndWhatWasPickedStayWhileTheStateLoadsAnew() {
        val shown = mutableStateOf(asking())
        show { shown.value }
        enter()
        more(Res.string.meals_lunch).performClick()

        shown.value = HistoryUiState()
        rule.waitForIdle()
        shown.value = asking()

        question().assertIsDisplayed()
        count(Res.string.meals_lunch, 5).assertIsDisplayed()
    }

    /** As after a scan while the question is open. A meal that nobody picked goes with the line. */
    @Test
    fun whatWasPickedStaysWhenTheNumbersChangeButNotOverTheMost() {
        fun with(line: UndatedLine) = state(summary = month(undated = listOf(line)))
        val shown = mutableStateOf(with(laterLine()))
        show { shown.value }
        tapTheUndatedLine(laterDays)
        repeat(3) { more(Res.string.meals_lunch).performClick() }
        more(Res.string.meals_dinner).performClick()

        shown.value = with(laterLine(most = MealBalance(6, 4, 6), left = MealBalance(1, 1, 0)))

        count(Res.string.meals_breakfast, 1).assertIsDisplayed()
        count(Res.string.meals_lunch, 4).assertIsDisplayed()
        count(Res.string.meals_dinner, 1).assertIsDisplayed()
        save()
        assertEquals(listOf("undated 1 $laterRange 1/4/1"), actions.calls)
    }

    @Test
    fun whatWasPickedSurvivesARotation() {
        val rotate = showWithRotation(asking())
        enter()
        more(Res.string.meals_lunch).performClick()

        rotate()

        question().assertIsDisplayed()
        count(Res.string.meals_lunch, 5).assertIsDisplayed()
        save()
        assertEquals(listOf("undated 1 $startRange 0/5/0"), actions.calls)
    }

    @Test
    fun aCancelledQuestionDoesNotComeBackWithARotation() {
        val rotate = showWithRotation(asking())
        enter()
        more(Res.string.meals_lunch).performClick()
        rule.onNodeWithText(string(Res.string.delete_data_cancel)).performClick()

        rotate()

        question().assertDoesNotExist()
        enter()
        count(Res.string.meals_lunch, 4).assertIsDisplayed()
    }

    @Test
    fun theQuestionIsGoneAfterTheTabWasLeft() {
        val isShown = showAsTab(asking())
        enter()

        leaveAndComeBack(isShown)

        question().assertDoesNotExist()
    }

    @Test
    fun theQuestionFitsWithLargeText() {
        rule.setContent {
            // A dialog has a window of its own, which takes the font scale from the activity and not from the test's override.
            val resources = LocalView.current.context.resources
            @Suppress("DEPRECATION")
            remember { resources.updateConfiguration(Configuration(resources.configuration).apply { fontScale = 2f }, resources.displayMetrics) }
            CompositionLocalProvider(LocalPlatformServices provides testPlatform) {
                MenzomatTheme { HistoryScreen(answered(MealBalance(0, 14, 10)), actions, today, isReading = false, onOpenSettings = {}) }
            }
        }
        tapTheUndatedLine()

        assertEquals(2f, question().fetchSemanticsNode().layoutInfo.density.fontScale)
        rule.assertNoWordIsBroken()
        rule.onNodeWithText(string(Res.string.delete_data_cancel)).assertIsDisplayed()
        rule.onNodeWithText(string(Res.string.card_save_confirm)).assertIsDisplayed()
        listOf(Res.string.meals_breakfast, Res.string.meals_lunch, Res.string.meals_dinner).forEach {
            fewer(it).performScrollTo().assertIsDisplayed()
            more(it).assertIsDisplayed()
        }
        suggestion().performScrollTo().assertIsDisplayed()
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
