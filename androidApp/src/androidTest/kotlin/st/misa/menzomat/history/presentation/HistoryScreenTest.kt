package st.misa.menzomat.history.presentation

import android.content.res.Configuration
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.isDialog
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateRange
import kotlinx.datetime.YearMonth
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
import st.misa.menzomat.history.domain.meals.CalendarDay
import st.misa.menzomat.history.domain.meals.CountedStart
import st.misa.menzomat.history.domain.meals.MealRecord
import st.misa.menzomat.history.domain.meals.MonthStart
import st.misa.menzomat.history.domain.meals.MonthSummary
import st.misa.menzomat.history.domain.meals.PeriodSummary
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
import st.misa.menzomat.shared.resources.history_delete
import st.misa.menzomat.shared.resources.history_delete_title
import st.misa.menzomat.shared.resources.history_description
import st.misa.menzomat.shared.resources.history_earlier
import st.misa.menzomat.shared.resources.history_fewer
import st.misa.menzomat.shared.resources.history_later
import st.misa.menzomat.shared.resources.history_month
import st.misa.menzomat.shared.resources.history_more
import st.misa.menzomat.shared.resources.history_no_meals
import st.misa.menzomat.shared.resources.history_not_known
import st.misa.menzomat.shared.resources.history_off
import st.misa.menzomat.shared.resources.history_privacy
import st.misa.menzomat.shared.resources.history_save_name
import st.misa.menzomat.shared.resources.history_scan_every_meal
import st.misa.menzomat.shared.resources.history_start_change
import st.misa.menzomat.shared.resources.history_start_enter
import st.misa.menzomat.shared.resources.history_start_notice
import st.misa.menzomat.shared.resources.history_start_question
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
import st.misa.menzomat.shared.resources.prompt_title
import st.misa.menzomat.testPlatform
import st.misa.menzomat.ui.platform.LocalPlatformServices
import st.misa.menzomat.ui.theme.MenzomatTheme
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

class HistoryScreenTest {
    @get:Rule
    val rule = createComposeRule()

    private fun string(res: StringResource, vararg args: Any): String = runBlocking { getString(res, *args) }

    private val ana = StudentOption(1, "Ana Anić", Faculty(4, "ns-pmf"), "209/22", "Novi Sad")
    private val marko = StudentOption(2, "Marko Marković", Faculty(4, "ns-pmf"), "15/23", "Beograd")
    private val today = LocalDate(2026, 12, 22)
    private val december = YearMonth(2026, 12)

    private fun month(
        meals: Map<Int, MealBalance> = mapOf(17 to MealBalance(0, 1, 2)),
        undated: List<MealRecord> = emptyList(),
    ) = MonthSummary(
        month = december,
        days = (1..31).map { day ->
            val date = LocalDate(2026, 12, day)
            CalendarDay(date, meals[day] ?: MealBalance(0, 0, 0), emptySet(), undated.any { date in it.days })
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
        start: CountedStart? = null,
    ) = HistoryUiState(
        isLoaded = true,
        isOn = isOn,
        unsavedCard = unsavedCard,
        students = students,
        selected = students.first(),
        mode = if (summary is YearSummary) PeriodMode.Year else PeriodMode.Month,
        monthPeriod = ShownPeriod(summary as? MonthSummary ?: month(), canGoEarlier, canGoLater, hasMealsEver, start),
        yearPeriod = ShownPeriod(summary as? YearSummary ?: year, canGoEarlier, canGoLater, hasMealsEver),
    )

    /** The start of December, up to its 22nd unless [upTo] says otherwise. [total] is null while it is asked for. */
    private fun start(
        total: MealBalance? = null,
        suggested: MealBalance = MealBalance(0, 5, 2),
        choices: Map<Meal, List<Int>> = mapOf(Meal.Breakfast to listOf(0), Meal.Lunch to listOf(1, 5, 15), Meal.Dinner to listOf(2, 12)),
        upTo: LocalDate = LocalDate(2026, 12, 22),
    ) = CountedStart(MonthStart(december, upTo, MealBalance(0, 1, 2), choices, suggested, isCertain = false), total)

    /** December once its start is known, with the unlogged meals before the 22nd undated. */
    private fun answered(total: MealBalance = MealBalance(0, 5, 2)) = state(
        summary = month(undated = listOf(MealRecord(LocalDate(2026, 12, 1)..LocalDate(2026, 12, 21), MealBalance(0, 4, 0)))),
        start = start(total),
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
        override fun onAnswerMonth(studentId: Long, month: YearMonth, eaten: MealBalance?) {
            calls += "answer $studentId $month ${eaten?.run { "$breakfast/$lunch/$dinner" }}"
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

    @Test
    fun aDayIsReadOutWithAllItsMeals() {
        show(state())

        val description = string(Res.string.history_description, "2026-12-17", meals(lunch = 1, dinner = 2))
        rule.onNodeWithContentDescription(description).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun anUndatedRangeIsWrittenOutAndItsDaysAreNotKnown() {
        val range = MealRecord(LocalDateRange(LocalDate(2026, 12, 15), LocalDate(2026, 12, 16)), MealBalance(0, 1, 0))
        show(state(summary = month(meals = emptyMap(), undated = listOf(range))))

        rule.onNodeWithText(string(Res.string.history_undated, "15–16\u00A0DEC")).performScrollTo().assertIsDisplayed()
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
    private fun showAtFixedSize(state: () -> HistoryUiState) = rule.setContent {
        CompositionLocalProvider(LocalPlatformServices provides testPlatform) {
            MenzomatTheme {
                Box(Modifier.requiredSize(360.dp, 600.dp).consumeWindowInsets(WindowInsets.safeDrawing)) {
                    HistoryScreen(state(), actions, today, isReading = false, onOpenSettings = {}, Modifier.testTag("screen"))
                }
            }
        }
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
        val long = StudentOption(3, "Aleksandra Stojadinović-Petrović", Faculty(4, "ns-pmf"), "1234/2022", "Novi Sad")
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
        show(state(start = start()))

        notice().assertIsDisplayed()
        question().assertDoesNotExist()
        enter()
        question().assertIsDisplayed()
        assertEquals(emptyList<String>(), actions.calls)
    }

    @Test
    fun closingTheQuestionSaysSo() {
        show(state(start = start()))

        rule.onNodeWithContentDescription(string(Res.string.error_dismiss)).performClick()
        assertEquals(listOf("answer 1 2026-12 null"), actions.calls)
    }

    @Test
    fun aMonthWithoutAnOpenQuestionHasNoNotice() {
        val shown = mutableStateOf(state())
        show { shown.value }
        rule.onNodeWithText(string(Res.string.history_start_enter)).assertDoesNotExist()

        shown.value = answered()
        rule.onNodeWithText(string(Res.string.history_start_enter)).assertDoesNotExist()
    }

    @Test
    fun aStartOnTheFirstNamesOneDay() {
        show(state(start = start(upTo = LocalDate(2026, 12, 1))))

        notice("2026-\u200B12-\u200B01").assertIsDisplayed()
        enter()
        question("2026-12-01").assertIsDisplayed()
    }

    @Test
    fun savingSendsTheSuggestedMeals() {
        show(state(start = start()))

        enter()
        save()
        assertEquals(listOf("answer 1 2026-12 0/5/2"), actions.calls)
        question().assertDoesNotExist()
    }

    /** The logged meals are in the month already, so asking for them too would look like some too many. */
    @Test
    fun onlyUnloggedMealsAreAskedFor() {
        show(state(start = start()))
        enter()

        // Of 5 lunches and 2 dinners, 1 and 2 are on the 22nd.
        count(Res.string.meals_breakfast, 0).assertIsDisplayed()
        count(Res.string.meals_lunch, 4).assertIsDisplayed()
        count(Res.string.meals_dinner, 0).assertIsDisplayed()
    }

    @Test
    fun plusGoesToTheNextTotalThatFits() {
        show(state(start = start()))
        enter()

        count(Res.string.meals_lunch, 4).assertIsDisplayed()
        more(Res.string.meals_lunch).performClick()
        count(Res.string.meals_lunch, 14).assertIsDisplayed()
        more(Res.string.meals_lunch).assertIsNotEnabled()
        // The only choice for it.
        more(Res.string.meals_breakfast).assertIsNotEnabled()
        fewer(Res.string.meals_breakfast).assertIsNotEnabled()
        save()
        assertEquals(listOf("answer 1 2026-12 0/15/2"), actions.calls)
    }

    @Test
    fun minusGoesToThePreviousTotalThatFits() {
        show(state(start = start()))
        enter()

        fewer(Res.string.meals_lunch).performClick()
        count(Res.string.meals_lunch, 0).assertIsDisplayed()
        fewer(Res.string.meals_lunch).assertIsNotEnabled()
        more(Res.string.meals_lunch).performClick()
        count(Res.string.meals_lunch, 4).assertIsDisplayed()
    }

    /** As when the rule was corrected after the student had answered. */
    @Test
    fun anAnswerThatNoLongerFitsGoesToTheNearestOnesThatDo() {
        show(answered(total = MealBalance(3, 7, 20)))
        tapTheUndatedLine()

        count(Res.string.meals_lunch, 6).assertIsDisplayed()
        fewer(Res.string.meals_lunch).performClick()
        count(Res.string.meals_lunch, 4).assertIsDisplayed()
        more(Res.string.meals_breakfast).assertIsNotEnabled()
        fewer(Res.string.meals_breakfast).performClick()
        more(Res.string.meals_dinner).assertIsNotEnabled()
        fewer(Res.string.meals_dinner).performClick()
        save()
        assertEquals(listOf("answer 1 2026-12 0/5/12"), actions.calls)
    }

    @Test
    fun aMealIsReadWithItsNumberAndItsChangesAreAnnounced() {
        show(state(start = start()))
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
        show(state(start = start()))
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

    private fun undatedLine() = rule.onNodeWithText(string(Res.string.history_undated, startDays))
    private fun tapTheUndatedLine() = undatedLine().performScrollTo().performClick()

    @Test
    fun theUndatedLineOpensTheQuestionAgain() {
        show(answered(total = MealBalance(0, 15, 2)))

        undatedLine().performScrollTo().assertHeightIsAtLeast(48.dp)
        assertEquals(
            string(Res.string.history_start_change),
            undatedLine().fetchSemanticsNode().config[SemanticsActions.OnClick].label,
        )
        tapTheUndatedLine()

        question().assertIsDisplayed()
        count(Res.string.meals_lunch, 14).assertIsDisplayed()
        // Unchanged numbers are an answer too.
        save()
        assertEquals(listOf("answer 1 2026-12 0/15/2"), actions.calls)
    }

    @Test
    fun onlyTheLineOfTheStartOpensTheQuestion() {
        val later = MealRecord(LocalDate(2026, 12, 23)..LocalDate(2026, 12, 25), MealBalance(0, 1, 0))
        val shown = answered()
        val summary = shown.monthPeriod?.summary as MonthSummary
        show(shown.copy(monthPeriod = shown.monthPeriod?.copy(summary = summary.copy(undated = summary.undated + later))))

        undatedLine().assertHasClickAction()
        rule.onNodeWithText(string(Res.string.history_undated, "23–25\u00A0DEC")).assertHasNoClickAction()
    }

    private fun closed(start: CountedStart = start()) = start.copy(total = null, isClosed = true)

    private fun assertRowOpensTheQuestion() {
        rule.onNodeWithText(string(Res.string.history_start_enter)).assertDoesNotExist()
        notice().performScrollTo().assertHasClickAction().assertHeightIsAtLeast(48.dp)
        assertEquals(
            string(Res.string.history_start_enter),
            notice().fetchSemanticsNode().config[SemanticsActions.OnClick].label,
        )
        notice().performClick()
        question().assertIsDisplayed()
        save()
        assertEquals(listOf("answer 1 2026-12 0/5/2"), actions.calls)
    }

    @Test
    fun aClosedQuestionCanBeOpenedAgain() {
        show(state(start = closed()))

        assertRowOpensTheQuestion()
    }

    @Test
    fun aClosedQuestionCanBeOpenedAgainInAMonthWithoutMeals() {
        show(state(summary = month(meals = emptyMap()), start = closed()))

        rule.onNodeWithText(string(Res.string.history_no_meals)).assertIsDisplayed()
        assertRowOpensTheQuestion()
    }

    @Test
    fun anAnswerWithoutUnloggedMealsCanBeChanged() {
        show(state(start = start(total = MealBalance(0, 1, 2))))

        notice().performScrollTo().performClick()
        count(Res.string.meals_lunch, 0).assertIsDisplayed()
        more(Res.string.meals_lunch).performClick()
        save()
        assertEquals(listOf("answer 1 2026-12 0/5/2"), actions.calls)
    }

    @Test
    fun aStartIsOfferedOnceAtMost() {
        val shown = mutableStateOf(answered())
        show { shown.value }
        // The undated range opens the question.
        notice().assertDoesNotExist()

        // Nothing to choose.
        val only = Meal.entries.associateWith { listOf(0) }
        shown.value = state(start = start(total = MealBalance(0, 0, 0), choices = only))
        notice().assertDoesNotExist()
    }

    @Test
    fun theYearDoesNotAsk() {
        show(state(summary = year, start = start()))

        rule.onNodeWithText("2026").assertIsDisplayed()
        notice().assertDoesNotExist()
    }

    /** Opens the question, picks something else, shows [other], and comes back to what was asked about. */
    private fun assertCloses(other: HistoryUiState) {
        val asking = state(students = listOf(ana, marko), start = start())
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
    fun anotherStudentClosesTheQuestion() = assertCloses(state(students = listOf(marko, ana), start = start()))

    @Test
    fun anotherMonthClosesTheQuestion() = assertCloses(
        state(
            summary = month().copy(month = YearMonth(2026, 11)),
            start = start().let { it.copy(start = it.start.copy(month = YearMonth(2026, 11), upTo = LocalDate(2026, 11, 22))) },
        ),
    )

    @Test
    fun aStartThatIsGoneClosesTheQuestion() = assertCloses(state())

    @Test
    fun theQuestionAndWhatWasPickedStayWhileTheStateLoadsAnew() {
        val shown = mutableStateOf(state(start = start()))
        show { shown.value }
        enter()
        more(Res.string.meals_lunch).performClick()

        shown.value = HistoryUiState()
        rule.waitForIdle()
        shown.value = state(start = start())

        question().assertIsDisplayed()
        count(Res.string.meals_lunch, 14).assertIsDisplayed()
    }

    @Test
    fun whatWasPickedSurvivesARotation() {
        val rotate = showWithRotation(state(start = start()))
        enter()
        more(Res.string.meals_lunch).performClick()

        rotate()

        question().assertIsDisplayed()
        count(Res.string.meals_lunch, 14).assertIsDisplayed()
        save()
        assertEquals(listOf("answer 1 2026-12 0/15/2"), actions.calls)
    }

    @Test
    fun aCancelledQuestionDoesNotComeBackWithARotation() {
        val rotate = showWithRotation(state(start = start()))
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
        val isShown = showAsTab(state(start = start()))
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
                MenzomatTheme { HistoryScreen(answered(MealBalance(0, 15, 12)), actions, today, isReading = false, onOpenSettings = {}) }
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
    }
}
