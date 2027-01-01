package st.misa.menzomat.card.presentation.card

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.WindowInsets
import androidx.compose.ui.test.WindowSize
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasProgressBarRangeInfo
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.core.graphics.Insets
import androidx.core.view.WindowInsetsCompat
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atTime
import kotlinx.datetime.plus
import kotlinx.datetime.toInstant
import kotlinx.datetime.todayIn
import kotlinx.datetime.yearMonth
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString
import org.junit.Rule
import org.junit.Test
import st.misa.menzomat.MainNavigation
import st.misa.menzomat.R
import st.misa.menzomat.card.domain.model.CardReadError
import st.misa.menzomat.card.domain.model.DecodeWarning
import st.misa.menzomat.card.domain.model.Faculty
import st.misa.menzomat.card.domain.model.Holder
import st.misa.menzomat.card.domain.model.Institution
import st.misa.menzomat.card.domain.model.MealBalance
import st.misa.menzomat.card.domain.model.NfcStatus
import st.misa.menzomat.card.domain.model.ProfileSelection
import st.misa.menzomat.card.domain.model.StudentCard
import st.misa.menzomat.card.domain.model.Validity
import st.misa.menzomat.card.domain.model.WarningReason
import st.misa.menzomat.core.domain.desfire.Aid
import st.misa.menzomat.core.domain.desfire.AppDump
import st.misa.menzomat.core.domain.desfire.CardDump
import st.misa.menzomat.history.presentation.StudentOption
import st.misa.menzomat.rememberMainTabs
import st.misa.menzomat.shared.resources.Res
import st.misa.menzomat.shared.resources.action_delete_data
import st.misa.menzomat.shared.resources.card_save
import st.misa.menzomat.shared.resources.card_save_confirm
import st.misa.menzomat.shared.resources.card_save_question
import st.misa.menzomat.shared.resources.card_save_question_meals
import st.misa.menzomat.shared.resources.card_title
import st.misa.menzomat.shared.resources.delete_data_cancel
import st.misa.menzomat.shared.resources.delete_data_confirm
import st.misa.menzomat.shared.resources.delete_data_title
import st.misa.menzomat.shared.resources.error_dismiss
import st.misa.menzomat.shared.resources.expiry_ago_other
import st.misa.menzomat.shared.resources.expiry_soon_other
import st.misa.menzomat.shared.resources.expiry_today
import st.misa.menzomat.shared.resources.expiry_yesterday
import st.misa.menzomat.shared.resources.error_tag_lost
import st.misa.menzomat.shared.resources.faculty_report
import st.misa.menzomat.shared.resources.faculty_unknown
import st.misa.menzomat.shared.resources.holder_unknown
import st.misa.menzomat.shared.resources.meals_breakfast
import st.misa.menzomat.shared.resources.meals_dinner
import st.misa.menzomat.shared.resources.meals_left_to_buy
import st.misa.menzomat.shared.resources.meals_line
import st.misa.menzomat.shared.resources.meals_lunch
import st.misa.menzomat.shared.resources.meals_next_month
import st.misa.menzomat.shared.resources.nfc_disabled_action
import st.misa.menzomat.shared.resources.nfc_disabled_title
import st.misa.menzomat.shared.resources.profile_auto
import st.misa.menzomat.shared.resources.profile_better_keep
import st.misa.menzomat.shared.resources.profile_better_switch
import st.misa.menzomat.shared.resources.profile_better_title
import st.misa.menzomat.shared.resources.profile_bg
import st.misa.menzomat.shared.resources.profile_low_confidence
import st.misa.menzomat.shared.resources.profile_ns
import st.misa.menzomat.shared.resources.profile_picker_title
import st.misa.menzomat.shared.resources.raw_save
import st.misa.menzomat.shared.resources.prompt_title
import st.misa.menzomat.shared.resources.reading_title
import st.misa.menzomat.shared.resources.scanned_earlier
import st.misa.menzomat.shared.resources.scanned_today
import st.misa.menzomat.shared.resources.scanned_yesterday
import st.misa.menzomat.shared.resources.unrecognized_pick
import st.misa.menzomat.shared.resources.unrecognized_title
import st.misa.menzomat.shared.resources.warning_line
import st.misa.menzomat.shared.resources.warning_truncated
import st.misa.menzomat.shared.resources.warnings_title
import st.misa.menzomat.ui.platform.LocalPlatformServices
import st.misa.menzomat.testPlatform
import st.misa.menzomat.ui.theme.MenzomatTheme
import kotlin.test.assertNotEquals
import kotlin.time.Clock
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class CardScreenTest {
    @get:Rule
    val rule = createComposeRule()

    private fun string(res: StringResource, vararg args: Any): String = runBlocking { getString(res, *args) }

    private val platform = testPlatform

    private val dump = CardDump("04AA", 0, listOf(AppDump(Aid(13))))
    private val ns = ProfileInfo("ns", "Novi Sad", "NS")
    private val other = ProfileInfo("bg", "Beograd", "BG")
    private val candidates = listOf(ProfileCandidate(ns, 100), ProfileCandidate(other, 0))

    private val card = StudentCard(
        // A name that stays in Latin with the phone in Cyrillic too.
        holder = Holder("Alex", "Anić"),
        cardNumber = "212503034",
        institution = Institution("Novi Sad", studyYear = 3, studentId = "209/22"),
        meals = MealBalance(breakfast = 1, lunch = 0, dinner = 2),
        cashBalanceRsd = 48,
    )

    private val today = Clock.System.todayIn(TimeZone.currentSystemDefault())

    private fun validUntil(daysFromToday: Int) =
        card.copy(validity = Validity(issuedOn = null, validUntil = today.plus(DatePeriod(days = daysFromToday))))

    private fun decoded(
        isAuto: Boolean = true,
        isLowConfidence: Boolean = false,
        betterMatch: ProfileCandidate? = null,
        card: StudentCard = this.card,
    ) = CardContent.Decoded(
        card = card,
        dump = dump,
        profile = ns,
        isAuto = isAuto,
        isLowConfidence = isLowConfidence,
        candidates = candidates,
        betterMatch = betterMatch,
    )

    private class RecordingActions : CardActions {
        val selections = mutableListOf<ProfileSelection>()
        var dismissed = 0
        var openedNfcSettings = 0
        var saved = 0
        var kept = 0
        val deleted = mutableListOf<String>()
        var reportedFaculty = 0
        val savedCard = mutableListOf<String>()
        val dismissedSaveNotice = mutableListOf<String>()
        val opened = mutableListOf<Long>()
        override fun onSelectProfile(selection: ProfileSelection) { selections += selection }
        override fun onOpenNfcSettings() { openedNfcSettings++ }
        override fun onShareDump() = Unit
        override fun onCopyDump() = Unit
        override fun onSaveDump() { saved++ }
        override fun onKeepProfile() { kept++ }
        override fun onDeleteData(cardUid: String) { deleted += cardUid }
        override fun onDismissError() { dismissed++ }
        override fun onReportUnknownFaculty() { reportedFaculty++ }
        override fun onSaveCard(cardUid: String) { savedCard += cardUid }
        override fun onDismissSaveNotice(cardUid: String) { dismissedSaveNotice += cardUid }
        override fun onOpenSavedCard(studentId: Long) { opened += studentId }
    }

    private fun show(state: CardUiState, actions: CardActions = NoCardActions) {
        rule.setContent {
            CompositionLocalProvider(LocalPlatformServices provides platform) {
                MenzomatTheme {
                    CardScreen(state, actions, onOpenSettings = {}, snackbarHostState = SnackbarHostState())
                }
            }
        }
    }

    @Test
    fun decodedCardShowsEveryMealCounter() {
        show(CardUiState(isLoaded = true, content = decoded()))

        rule.onNodeWithContentDescription("${string(Res.string.meals_breakfast)}: 1").assertIsDisplayed()
        rule.onNodeWithContentDescription("${string(Res.string.meals_lunch)}: 0").assertIsDisplayed()
        rule.onNodeWithContentDescription("${string(Res.string.meals_dinner)}: 2").assertIsDisplayed()
        rule.onNodeWithText("Alex Anić").assertIsDisplayed()
    }

    @Test
    fun leftToBuyIsAnnouncedWithoutAVisibleSentence() {
        val withLeftToBuy = card.copy(mealsLeftToBuy = MealBalance(breakfast = 31, lunch = 28, dinner = 21))
        show(CardUiState(isLoaded = true, content = decoded().copy(card = withLeftToBuy)))

        val summary = string(Res.string.meals_line, 31, 28, 21)
        rule.onNodeWithContentDescription(string(Res.string.meals_left_to_buy, summary)).assertIsDisplayed()
    }

    @Test
    fun anEmptyNextMonthShowsOnceItsMealsAreOnSale() {
        val state = decoded(card = card.copy(nextMonthMeals = MealBalance.NONE)).copy(nextMonthOnSaleFrom = 1)
        show(CardUiState(isLoaded = true, content = state))

        val summary = string(Res.string.meals_line, 0, 0, 0)
        rule.onNodeWithContentDescription(string(Res.string.meals_next_month, summary)).assertIsDisplayed()
    }

    private fun scannedAt(daysAgo: Int, card: StudentCard = this.card): CardUiState {
        val readAt = today.plus(DatePeriod(days = -daysAgo)).atTime(17, 55).toInstant(TimeZone.currentSystemDefault())
        return CardUiState(isLoaded = true, content = decoded(card = card).copy(dump = dump.copy(readAtEpochMillis = readAt.toEpochMilliseconds())))
    }

    @Test
    fun theScanTimeIsTheLastThingOnTheMealsCard() {
        show(scannedAt(daysAgo = 0, card = card.copy(mealsLeftToBuy = MealBalance(31, 28, 21), nextMonthMeals = MealBalance(1, 2, 3))))

        val line = rule.onNodeWithText(string(Res.string.scanned_today, "17:55")).assertIsDisplayed().getUnclippedBoundsInRoot()
        val nextMonth = string(Res.string.meals_next_month, string(Res.string.meals_line, 1, 2, 3))
        assertTrue(line.top > rule.onNodeWithContentDescription(nextMonth).getUnclippedBoundsInRoot().bottom)
    }

    @Test
    fun aCardScannedYesterdaySaysSo() {
        show(scannedAt(daysAgo = 1))
        rule.onNodeWithText(string(Res.string.scanned_yesterday, "17:55")).assertIsDisplayed()
    }

    @Test
    fun aCardScannedEarlierSaysOnWhichDay() {
        show(scannedAt(daysAgo = 12))
        rule.onNodeWithText(string(Res.string.scanned_earlier, today.plus(DatePeriod(days = -12)).toString(), "17:55")).assertIsDisplayed()
    }

    @Test
    fun theScanTimeStaysOnceTheRowsOfAPassedMonthAreGone() {
        val lastMonth = today.plus(DatePeriod(months = -1)).yearMonth
        val leftToBuy = MealBalance(31, 28, 21)
        show(scannedAt(daysAgo = 0, card = card.copy(balanceMonth = lastMonth, mealsLeftToBuy = leftToBuy)))

        rule.onNodeWithText(string(Res.string.scanned_today, "17:55")).assertIsDisplayed()
        rule.onNodeWithContentDescription(string(Res.string.meals_left_to_buy, string(Res.string.meals_line, 31, 28, 21))).assertDoesNotExist()
    }

    @Test
    fun idleCardAsksToTapTheCard() {
        show(CardUiState(isLoaded = true))
        rule.onNodeWithText(string(Res.string.prompt_title)).assertIsDisplayed()
    }

    @Test
    fun readingStateReplacesThePrompt() {
        show(CardUiState(isLoaded = true, isReading = true))
        rule.onNodeWithText(string(Res.string.reading_title)).assertIsDisplayed()
        rule.onNodeWithText(string(Res.string.prompt_title)).assertDoesNotExist()
    }

    @Test
    fun choosingAProfileInThePickerIsReported() {
        val actions = RecordingActions()
        show(CardUiState(isLoaded = true, content = CardContent.Unrecognized(dump, candidates)), actions)

        rule.onNodeWithText(string(Res.string.unrecognized_pick)).performScrollTo().performClick()
        rule.onNodeWithText(string(Res.string.profile_bg)).performClick()

        assertEquals(listOf<ProfileSelection>(ProfileSelection.Manual("bg")), actions.selections)
    }

    @Test
    fun pickerOffersAutomaticDetection() {
        val actions = RecordingActions()
        show(CardUiState(isLoaded = true, selection = ProfileSelection.Manual("bg"), content = CardContent.Unrecognized(dump, candidates)), actions)

        rule.onNodeWithText(string(Res.string.unrecognized_pick)).performScrollTo().performClick()
        rule.onNodeWithText(string(Res.string.profile_auto)).performClick()

        assertEquals(listOf<ProfileSelection>(ProfileSelection.Auto), actions.selections)
    }

    @Test
    fun aBetterMatchAsksBeforeSwitching() {
        val actions = RecordingActions()
        show(CardUiState(isLoaded = true, content = decoded(isAuto = false, betterMatch = ProfileCandidate(ns, 100))), actions)

        rule.onNodeWithText(string(Res.string.profile_better_title, string(Res.string.profile_ns))).assertIsDisplayed()
        rule.onNodeWithText(string(Res.string.profile_better_switch)).performClick()

        assertEquals(listOf<ProfileSelection>(ProfileSelection.Auto), actions.selections)
    }

    @Test
    fun aBetterMatchCanBeDeclined() {
        val actions = RecordingActions()
        show(CardUiState(isLoaded = true, content = decoded(isAuto = false, betterMatch = ProfileCandidate(ns, 100))), actions)

        rule.onNodeWithText(string(Res.string.profile_better_keep)).performClick()

        assertEquals(1, actions.kept)
        assertEquals(emptyList<ProfileSelection>(), actions.selections)
    }

    @Test
    fun withoutABetterMatchNothingIsAsked() {
        show(CardUiState(isLoaded = true, content = decoded()))
        rule.onNodeWithText(string(Res.string.profile_better_switch)).assertDoesNotExist()
    }

    @Test
    fun forcedProfileThatDoesNotMatchIsFlagged() {
        show(CardUiState(isLoaded = true, content = decoded(isLowConfidence = true)))
        rule.onNodeWithText(string(Res.string.profile_low_confidence, string(Res.string.profile_ns))).assertIsDisplayed()
    }

    @Test
    fun unrecognizedCardOffersAProfileToTry() {
        show(CardUiState(isLoaded = true, content = CardContent.Unrecognized(dump, candidates)))
        rule.onNodeWithText(string(Res.string.unrecognized_title)).assertIsDisplayed()
        rule.onNodeWithText(string(Res.string.unrecognized_pick)).assertIsDisplayed()
    }

    @Test
    fun rawDataCanBeSavedToAFile() {
        val actions = RecordingActions()
        show(CardUiState(isLoaded = true, content = CardContent.Unrecognized(dump, candidates)), actions)

        rule.onNodeWithText(string(Res.string.raw_save)).performScrollTo().performClick()
        assertEquals(1, actions.saved)
    }

    @Test
    fun deletingTheSavedCardAsksFirst() {
        val actions = RecordingActions()
        show(CardUiState(isLoaded = true, content = decoded()), actions)

        rule.onNodeWithContentDescription(string(Res.string.action_delete_data)).performClick()
        rule.onNodeWithText(string(Res.string.delete_data_title)).assertIsDisplayed()
        assertEquals(emptyList<String>(), actions.deleted)

        rule.onNodeWithText(string(Res.string.delete_data_confirm)).performClick()
        assertEquals(listOf(dump.uid), actions.deleted)
    }

    @Test
    fun decliningKeepsTheSavedCard() {
        val actions = RecordingActions()
        show(CardUiState(isLoaded = true, content = decoded()), actions)

        rule.onNodeWithContentDescription(string(Res.string.action_delete_data)).performClick()
        rule.onNodeWithText(string(Res.string.delete_data_cancel)).performClick()

        assertEquals(emptyList<String>(), actions.deleted)
        rule.onNodeWithText(string(Res.string.delete_data_title)).assertDoesNotExist()
    }

    @Test
    fun anotherCardClosesTheDeleteQuestionForGood() {
        val actions = RecordingActions()
        val first = CardUiState(isLoaded = true, content = decoded())
        var state by mutableStateOf(first)
        rule.setContent {
            CompositionLocalProvider(LocalPlatformServices provides platform) {
                MenzomatTheme {
                    CardScreen(state, actions, onOpenSettings = {}, snackbarHostState = SnackbarHostState())
                }
            }
        }
        rule.onNodeWithContentDescription(string(Res.string.action_delete_data)).performClick()

        // The same card read again keeps the question.
        state = first.copy(content = decoded().copy(dump = dump.copy(readAtEpochMillis = 1)))
        rule.onNodeWithText(string(Res.string.delete_data_title)).assertIsDisplayed()

        state = first.copy(content = decoded().copy(dump = dump.copy(uid = "04BB")))
        rule.onNodeWithText(string(Res.string.delete_data_title)).assertDoesNotExist()

        state = first
        rule.onNodeWithText(string(Res.string.delete_data_title)).assertDoesNotExist()
        assertEquals(emptyList<String>(), actions.deleted)
    }

    /** The card page in a window too low for it, so that it scrolls on any device. */
    private fun showLow(state: () -> CardUiState) = rule.setContent {
        CompositionLocalProvider(LocalPlatformServices provides platform) {
            MenzomatTheme {
                Box(Modifier.height(320.dp)) {
                    CardScreen(state(), NoCardActions, onOpenSettings = {}, snackbarHostState = SnackbarHostState())
                }
            }
        }
    }

    private fun scrollDown() {
        rule.onNode(hasScrollAction()).performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, 300f) }
        rule.waitForIdle()
        assertNotEquals(0f, position())
    }

    private fun position() = rule.onNode(hasScrollAction()).fetchSemanticsNode().config[SemanticsProperties.VerticalScrollAxisRange].value()

    @Test
    fun aReadErrorBringsThePageToItsTop() {
        val first = CardUiState(isLoaded = true, content = decoded())
        var state by mutableStateOf(first)
        showLow { state }
        scrollDown()

        state = first.copy(error = CardReadError.TagLost)

        rule.waitForIdle()
        assertEquals(0f, position())
    }

    @Test
    fun anotherCardStartsAtItsTopAndTheSameOneKeepsThePlace() {
        val first = CardUiState(isLoaded = true, content = decoded())
        var state by mutableStateOf(first)
        showLow { state }
        scrollDown()
        val scrolled = position()

        state = first.copy(content = decoded().copy(dump = dump.copy(readAtEpochMillis = 1)))
        rule.waitForIdle()
        assertEquals(scrolled, position())

        state = first.copy(content = decoded().copy(dump = dump.copy(uid = "04BB")))
        rule.waitForIdle()
        assertEquals(0f, position())
    }

    /** How wide one meal is beside the rail, in a window of this width: a column of its own takes less than half. */
    private fun widthOfAMeal(window: Dp): Dp {
        rule.setContent {
            DeviceConfigurationOverride(DeviceConfigurationOverride.WindowSize(DpSize(window, 900.dp))) {
                CompositionLocalProvider(LocalPlatformServices provides platform) {
                    MenzomatTheme {
                        MainNavigation(rememberMainTabs()) {
                            CardScreen(
                                CardUiState(isLoaded = true, content = decoded()),
                                NoCardActions,
                                onOpenSettings = {},
                                snackbarHostState = SnackbarHostState(),
                            )
                        }
                    }
                }
            }
        }
        val meal = rule.onNodeWithContentDescription("${string(Res.string.meals_breakfast)}: 1").getUnclippedBoundsInRoot()
        return meal.right - meal.left
    }

    @Test
    fun besideTheRailAPageTooNarrowForTwoColumnsHasOne() {
        val width = widthOfAMeal(window = 610.dp)
        assertTrue(width > 100.dp, "a meal is $width wide")
    }

    @Test
    fun besideTheRailAPageWithRoomForTwoColumnsHasThem() {
        val width = widthOfAMeal(window = 700.dp)
        assertTrue(width < 100.dp, "a meal is $width wide")
    }

    /** A page wider than its body, with a cutout [left] or [right] of it that [taken] says a rail keeps clear of. */
    private fun assertTitleIsInLineWithTheName(left: Int = 0, right: Int = 0, taken: WindowInsets = WindowInsets(0, 0, 0, 0)) {
        val cutout = WindowInsetsCompat.Builder().setInsets(WindowInsetsCompat.Type.displayCutout(), Insets.of(left, 0, right, 0)).build()
        rule.setContent {
            DeviceConfigurationOverride(DeviceConfigurationOverride.WindowInsets(cutout)) {
                CompositionLocalProvider(LocalPlatformServices provides platform) {
                    MenzomatTheme {
                        Box(Modifier.requiredSize(1000.dp, 500.dp).consumeWindowInsets(taken)) {
                            CardScreen(
                                CardUiState(isLoaded = true, content = decoded()),
                                NoCardActions,
                                onOpenSettings = {},
                                snackbarHostState = SnackbarHostState(),
                            )
                        }
                    }
                }
            }
        }
        val title = rule.onNodeWithText(string(Res.string.card_title)).getUnclippedBoundsInRoot()
        val name = rule.onNodeWithText("Alex Anić").getUnclippedBoundsInRoot()
        assertEquals(name.left.value, title.left.value, absoluteTolerance = 1f)
    }

    @Test
    fun theTitleIsInLineWithTheNameBesideARailAtTheCutout() = assertTitleIsInLineWithTheName(left = 120, taken = WindowInsets(left = 120))

    @Test
    fun theTitleIsInLineWithTheNameWithACutoutOnEitherSide() = assertTitleIsInLineWithTheName(left = 120, right = 60)

    @Test
    fun withoutASavedCardThereIsNothingToDelete() {
        show(CardUiState(isLoaded = true))
        rule.onNodeWithContentDescription(string(Res.string.action_delete_data)).assertDoesNotExist()
    }

    @Test
    fun aCardThatIsNotSavedAsksToBeSaved() {
        val actions = RecordingActions()
        show(CardUiState(isLoaded = true, content = decoded(), saveOffer = SaveOffer.Notice), actions)

        rule.onNodeWithText(string(Res.string.card_save_question)).assertIsDisplayed()
        rule.onNodeWithContentDescription(string(Res.string.card_save)).assertDoesNotExist()
        rule.onNodeWithText(string(Res.string.card_save_confirm)).performClick()

        assertEquals(listOf(dump.uid), actions.savedCard)
        assertEquals(emptyList(), actions.dismissedSaveNotice)
    }

    @Test
    fun withHistoryOnTheNoticeAsksAboutMealsTooAndCanBeClosed() {
        val actions = RecordingActions()
        show(CardUiState(isLoaded = true, content = decoded(), saveOffer = SaveOffer.Notice, isHistoryOn = true), actions)

        rule.onNodeWithText(string(Res.string.card_save_question_meals)).assertIsDisplayed()
        rule.onNodeWithContentDescription(string(Res.string.error_dismiss)).performClick()

        assertEquals(listOf(dump.uid), actions.dismissedSaveNotice)
        assertEquals(emptyList(), actions.savedCard)
    }

    @Test
    fun theBookmarkSavesACardWhoseNoticeWasClosed() {
        val actions = RecordingActions()
        show(CardUiState(isLoaded = true, content = decoded(), saveOffer = SaveOffer.Icon), actions)

        rule.onNodeWithText(string(Res.string.card_save_question)).assertDoesNotExist()
        rule.onNodeWithContentDescription(string(Res.string.card_save)).performClick()

        assertEquals(listOf(dump.uid), actions.savedCard)
    }

    @Test
    fun theNameOpensAMenuOfSavedCards() {
        val actions = RecordingActions()
        val choices = CardChoices(
            listOf(
                StudentOption(StudentOption.UNSAVED, "Alex Anić", Faculty(4, "ns-pmf"), "209/22", ns),
                StudentOption(7, "Marko Marković", Faculty(4, "ns-pmf"), "15/23", ns),
            ),
            shownId = StudentOption.UNSAVED,
        )
        show(CardUiState(isLoaded = true, content = decoded(), cardChoices = choices), actions)
        rule.onNodeWithText("Marko Marković").assertDoesNotExist()

        rule.onNodeWithText("Alex Anić").assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading)).performClick()
        rule.onNode(isSelected()).assertTextEquals("Alex Anić", "209/22 · Novi Sad")
        rule.onNodeWithText("Marko Marković").performClick()

        assertEquals(listOf(7L), actions.opened)
        rule.onNodeWithText("Marko Marković").assertDoesNotExist()
    }

    @Test
    fun anUnrecognizedCardCanBeLeftForASavedOne() {
        val actions = RecordingActions()
        val choices = CardChoices(
            listOf(
                StudentOption(StudentOption.UNSAVED, name = null, faculty = null, index = "", city = null),
                StudentOption(7, "Marko Marković", Faculty(4, "ns-pmf"), "15/23", ns),
            ),
            shownId = StudentOption.UNSAVED,
        )
        show(CardUiState(isLoaded = true, content = CardContent.Unrecognized(dump, candidates), cardChoices = choices), actions)

        rule.onNodeWithText(string(Res.string.unrecognized_title)).assertIsDisplayed()
        rule.onNodeWithText(string(Res.string.holder_unknown)).performClick()
        rule.onNode(isSelected()).assertTextEquals(string(Res.string.holder_unknown))
        rule.onNodeWithText("Marko Marković").performClick()

        assertEquals(listOf(7L), actions.opened)
    }

    @Test
    fun anUnrecognizedCardWithoutSavedOnesHasNoName() {
        show(CardUiState(isLoaded = true, content = CardContent.Unrecognized(dump, candidates)))
        rule.onNodeWithText(string(Res.string.holder_unknown)).assertDoesNotExist()
    }

    @Test
    fun withoutAnotherCardTheNameIsNotAButton() {
        show(CardUiState(isLoaded = true, content = decoded()))
        rule.onNodeWithText("Alex Anić").assertHasNoClickAction()
    }

    @Test
    fun aCardThatExpiredYesterdaySaysSo() {
        show(CardUiState(isLoaded = true, content = decoded(card = validUntil(-1))))
        rule.onNodeWithText(string(Res.string.expiry_yesterday)).assertIsDisplayed()
    }

    @Test
    fun aCardThatExpiredEarlierSaysHowLongAgo() {
        show(CardUiState(isLoaded = true, content = decoded(card = validUntil(-5))))
        rule.onNodeWithText(string(Res.string.expiry_ago_other, 5)).assertIsDisplayed()
    }

    @Test
    fun aCardAboutToExpireSaysHowSoon() {
        show(CardUiState(isLoaded = true, content = decoded(card = validUntil(10))))
        rule.onNodeWithText(string(Res.string.expiry_soon_other, 10)).assertIsDisplayed()
    }

    @Test
    fun aCardThatExpiresTodaySaysSo() {
        show(CardUiState(isLoaded = true, content = decoded(card = validUntil(0))))
        rule.onNodeWithText(string(Res.string.expiry_today)).assertIsDisplayed()
    }

    @Test
    fun aCardThatIsValidForLongerShowsNoWarning() {
        show(CardUiState(isLoaded = true, content = decoded(card = validUntil(400))))
        rule.onNodeWithText(string(Res.string.expiry_today)).assertDoesNotExist()
        rule.onNodeWithText(string(Res.string.expiry_yesterday)).assertDoesNotExist()
    }

    @Test
    fun aPassedDateCountsAsRenewedWhereRenewalsAreNotWritten() {
        val passed = today.plus(DatePeriod(days = -1))
        val validity = Validity(issuedOn = null, validUntil = passed, renewedUntil = passed.plus(DatePeriod(years = 1)))
        show(CardUiState(isLoaded = true, content = decoded(card = card.copy(validity = validity))))
        rule.onNodeWithText(string(Res.string.expiry_yesterday)).assertDoesNotExist()
    }

    @Test
    fun errorCanBeDismissed() {
        val actions = RecordingActions()
        show(CardUiState(isLoaded = true, error = CardReadError.TagLost), actions)

        rule.onNodeWithText(string(Res.string.error_tag_lost)).assertIsDisplayed()
        rule.onNodeWithContentDescription(string(Res.string.error_dismiss)).performClick()
        assertEquals(1, actions.dismissed)
    }

    @Test
    fun disabledNfcLinksToTheSystemSettings() {
        val actions = RecordingActions()
        show(CardUiState(isLoaded = true, nfcStatus = NfcStatus.Disabled), actions)

        rule.onNodeWithText(string(Res.string.nfc_disabled_action)).performClick()
        assertTrue(actions.openedNfcSettings == 1)
    }

    @Test
    fun disabledNfcAboveAStoredCardStillLinksToTheSystemSettings() {
        val actions = RecordingActions()
        show(CardUiState(isLoaded = true, nfcStatus = NfcStatus.Disabled, content = decoded()), actions)

        rule.onNodeWithText(string(Res.string.nfc_disabled_title)).assertIsDisplayed()
        rule.onNodeWithText(string(Res.string.nfc_disabled_action)).performClick()
        assertEquals(1, actions.openedNfcSettings)
    }

    @Test
    fun unreadableFieldsAreListedOnceTheWarningIsOpened() {
        val warning = DecodeWarning("faculty", WarningReason.Truncated)
        show(CardUiState(isLoaded = true, content = decoded(card = card.copy(warnings = listOf(warning)))))
        val line = string(Res.string.warning_line, warning.field, string(Res.string.warning_truncated))

        rule.onNodeWithText(line).assertDoesNotExist()
        rule.onNodeWithText(string(Res.string.warnings_title)).performScrollTo().performClick()
        rule.onNodeWithText(line).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun unknownFacultyCanBeReported() {
        val actions = RecordingActions()
        val unknown = card.copy(institution = Institution("Novi Sad", faculty = Faculty(7)))
        show(CardUiState(isLoaded = true, content = decoded(card = unknown)), actions)

        rule.onNodeWithText(string(Res.string.faculty_unknown)).assertIsDisplayed()
        rule.onNodeWithText(string(Res.string.faculty_report)).performClick()
        assertEquals(1, actions.reportedFaculty)
    }

    @Test
    fun knownFacultyShowsNoNotice() {
        val known = card.copy(institution = Institution("Novi Sad", faculty = Faculty(1, "ns-ftn")))
        show(CardUiState(isLoaded = true, content = decoded(card = known)))

        rule.onNodeWithText(string(Res.string.faculty_unknown)).assertDoesNotExist()
    }

    @Test
    fun aReadErrorIsAnnouncedWhenItAppears() {
        show(CardUiState(isLoaded = true, content = decoded(), error = CardReadError.TagLost))

        val isAnnounced = SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite)
        rule.onNode(isAnnounced and hasAnyDescendant(hasText(string(Res.string.error_tag_lost)))).assertIsDisplayed()
    }

    @Test
    fun theTitleIsAHeading() {
        show(CardUiState(isLoaded = true, content = decoded()))

        rule.onNodeWithText(string(Res.string.card_title)).assert(isHeading())
    }

    /** The bar of a new read lies over the page: it moves nothing, and is seen wherever the page is scrolled to. */
    @Test
    fun aNewReadShowsItsProgressOverThePage() {
        val state = mutableStateOf(CardUiState(isLoaded = true, content = decoded()))
        rule.setContent {
            CompositionLocalProvider(LocalPlatformServices provides platform) {
                MenzomatTheme {
                    // Too low for the page, so that it scrolls on any device.
                    Box(Modifier.height(320.dp)) {
                        CardScreen(state.value, NoCardActions, onOpenSettings = {}, snackbarHostState = SnackbarHostState())
                    }
                }
            }
        }
        val before = rule.onNodeWithText("Alex Anić").getUnclippedBoundsInRoot()

        state.value = state.value.copy(isReading = true)

        assertEquals(before, rule.onNodeWithText("Alex Anić").getUnclippedBoundsInRoot())
        rule.onNodeWithContentDescription("${string(Res.string.meals_dinner)}: 2").performScrollTo()
        rule.onNode(hasProgressBarRangeInfo(ProgressBarRangeInfo.Indeterminate)).assertIsDisplayed()
    }

    @Test
    fun thePickersTitleStartsWhereItsRowsDo() {
        show(CardUiState(isLoaded = true, content = CardContent.Unrecognized(dump, candidates)))
        rule.onNodeWithText(string(Res.string.unrecognized_pick)).performScrollTo().performClick()

        val title = rule.onNodeWithText(string(Res.string.profile_picker_title)).getUnclippedBoundsInRoot()
        // The row is named after its text, so both have it, and only the text itself is laid out as one.
        val isText = SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult)
        val row = rule.onNode(hasText(string(Res.string.profile_auto)) and isText, useUnmergedTree = true).getUnclippedBoundsInRoot()
        assertEquals(row.left, title.left)
    }
}
