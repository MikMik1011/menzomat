package st.misa.menzomat.card.presentation.settings

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.WindowInsets
import androidx.compose.ui.test.WindowSize
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.core.graphics.Insets
import androidx.core.view.WindowInsetsCompat
import kotlinx.coroutines.runBlocking
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString
import org.junit.Rule
import org.junit.Test
import st.misa.menzomat.FakeCardTapOpening
import st.misa.menzomat.FakeWidgetPinner
import st.misa.menzomat.card.domain.model.AppSettings
import st.misa.menzomat.shared.resources.Res
import st.misa.menzomat.shared.resources.about_report
import st.misa.menzomat.shared.resources.about_source
import st.misa.menzomat.shared.resources.about_tip
import st.misa.menzomat.shared.resources.history_title
import st.misa.menzomat.shared.resources.legal_license
import st.misa.menzomat.shared.resources.legal_privacy
import st.misa.menzomat.shared.resources.legal_terms
import st.misa.menzomat.shared.resources.settings_legal_section
import st.misa.menzomat.shared.resources.settings_open_on_tap
import st.misa.menzomat.shared.resources.settings_profile_auto
import st.misa.menzomat.shared.resources.settings_quick_access_section
import st.misa.menzomat.shared.resources.settings_theme_section
import st.misa.menzomat.shared.resources.settings_title
import st.misa.menzomat.shared.resources.settings_widget_add
import st.misa.menzomat.shared.resources.settings_widget_failed
import st.misa.menzomat.shared.resources.settings_widget_next_meal
import st.misa.menzomat.shared.resources.settings_widget_size
import st.misa.menzomat.testPlatform
import st.misa.menzomat.ui.platform.LocalPlatformServices
import st.misa.menzomat.ui.platform.PinnableWidget
import st.misa.menzomat.ui.platform.PlatformServices
import st.misa.menzomat.ui.theme.MenzomatTheme
import kotlin.test.assertEquals
import st.misa.menzomat.shared.resources.settings_profile_section

class SettingsScreenTest {
    @get:Rule
    val rule = createComposeRule()

    private fun string(res: StringResource): String = runBlocking { getString(res) }

    private val opened = mutableListOf<String>()

    private fun show(
        actions: SettingsActions = NoSettingsActions,
        platform: PlatformServices = testPlatform,
        settings: AppSettings = AppSettings(),
    ) {
        val uriHandler = object : UriHandler { override fun openUri(uri: String) { opened += uri } }
        rule.setContent {
            CompositionLocalProvider(LocalPlatformServices provides platform, LocalUriHandler provides uriHandler) {
                MenzomatTheme {
                    SettingsScreen(SettingsUiState(settings), actions, onBack = {})
                }
            }
        }
    }

    @Test
    fun aboutShowsTheVersionAndAllLinks() {
        show()
        rule.onNodeWithText(testPlatform.appInfo.versionName).performScrollTo().assertIsDisplayed()
        rule.onNodeWithText(string(Res.string.about_source)).performScrollTo().assertIsDisplayed()
        rule.onNodeWithText(string(Res.string.about_tip)).performScrollTo().assertIsDisplayed()
    }

    /** A row is one thing to a screen reader: its name and what it does. */
    @Test
    fun everyRowSaysItsNameAndWhatItIs() {
        show()
        fun roleOf(label: StringResource) =
            rule.onNodeWithText(string(label)).assertTextEquals(string(label)).assertHasClickAction().fetchSemanticsNode().config[SemanticsProperties.Role]

        assertEquals(Role.Switch, roleOf(Res.string.history_title))
        assertEquals(Role.Button, roleOf(Res.string.about_source))
        assertEquals(Role.RadioButton, roleOf(Res.string.settings_profile_auto))
        rule.onNodeWithText(string(Res.string.settings_profile_auto)).assertIsSelected()
    }

    /** One that does nothing is another kind of list item. */
    @Test
    fun theTextOfEveryRowStartsOnTheSameLine() {
        show()
        fun startOf(text: String) = rule.onNodeWithText(text, useUnmergedTree = true).getUnclippedBoundsInRoot().left

        assertEquals(startOf(testPlatform.appInfo.versionName), startOf(string(Res.string.about_source)))
    }

    @Test
    fun legalShowsThePolicyTheTermsAndTheLicense() {
        show()
        rule.onNodeWithText(string(Res.string.settings_legal_section)).performScrollTo().assertIsDisplayed()
        rule.onNodeWithText(string(Res.string.legal_privacy)).performScrollTo().assertIsDisplayed()
        rule.onNodeWithText(string(Res.string.legal_terms)).performScrollTo().assertIsDisplayed()
        rule.onNodeWithText(string(Res.string.legal_license)).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun linksOpenOutsideTheApp() {
        show()
        rule.onNodeWithText(string(Res.string.about_source)).performScrollTo().performClick()
        rule.onNodeWithText(string(Res.string.about_tip)).performScrollTo().performClick()
        rule.onNodeWithText(string(Res.string.legal_privacy)).performScrollTo().performClick()
        rule.onNodeWithText(string(Res.string.legal_terms)).performScrollTo().performClick()
        rule.onNodeWithText(string(Res.string.legal_license)).performScrollTo().performClick()
        assertEquals(
            listOf(
                "https://github.com/MikMik1011/menzomat",
                "https://misa.st/support",
                "https://github.com/MikMik1011/menzomat/blob/main/docs/privacy-policy.md",
                "https://github.com/MikMik1011/menzomat/blob/main/docs/terms-of-service.md",
                "https://github.com/MikMik1011/menzomat/blob/main/LICENSE",
            ),
            opened,
        )
    }

    @Test
    fun reportingABugIsOfferedInAbout() {
        var reported = 0
        val actions = object : SettingsActions by NoSettingsActions {
            override fun onReportBug() { reported++ }
        }
        show(actions)

        rule.onNodeWithText(string(Res.string.about_report)).performScrollTo().assertIsDisplayed().performClick()
        assertEquals(1, reported)
    }

    @Test
    fun theHistorySwitchReportsBeingTurnedOn() {
        val switched = mutableListOf<Boolean>()
        show(recordingHistory(switched))

        rule.onNodeWithText(string(Res.string.history_title)).performScrollTo().assertIsOff().performClick()
        assertEquals(listOf(true), switched)
    }

    @Test
    fun theHistorySwitchReportsBeingTurnedOff() {
        val switched = mutableListOf<Boolean>()
        show(recordingHistory(switched), settings = AppSettings(isHistoryOn = true))

        rule.onNodeWithText(string(Res.string.history_title)).performScrollTo().assertIsOn().performClick()
        assertEquals(listOf(false), switched)
    }

    private fun recordingHistory(switched: MutableList<Boolean>) = object : SettingsActions by NoSettingsActions {
        override fun onToggleHistory(isOn: Boolean) { switched += isOn }
    }

    @Test
    fun pickingAWidgetAddsItAndClosesThePicker() {
        val pinner = FakeWidgetPinner()
        show(platform = testPlatform(pinner))

        PinnableWidget.entries.forEach { widget ->
            rule.onNodeWithText(string(Res.string.settings_widget_add)).performScrollTo().performClick()
            rule.onNodeWithText(runBlocking { getString(Res.string.settings_widget_size, widget.columns, widget.rows) }).performClick()
            rule.onNodeWithText(string(Res.string.settings_widget_next_meal)).assertDoesNotExist()
        }
        assertEquals(PinnableWidget.entries.toList(), pinner.pinned)
    }

    @Test
    fun aRefusedWidgetSaysSo() {
        show(platform = testPlatform(FakeWidgetPinner(takesRequests = false)))

        rule.onNodeWithText(string(Res.string.settings_widget_add)).performScrollTo().performClick()
        rule.onNodeWithText(string(Res.string.settings_widget_next_meal)).performClick()
        rule.onNodeWithText(string(Res.string.settings_widget_failed)).assertIsDisplayed()
    }

    @Test
    fun widgetsAreNotOfferedWhenTheHomeScreenCannotTakeThem() {
        show(platform = testPlatform(FakeWidgetPinner(isSupported = false)))

        rule.onNodeWithText(string(Res.string.settings_widget_add)).assertDoesNotExist()
    }

    @Test
    fun openingOnATapIsOffUntilTurnedOn() {
        val opening = FakeCardTapOpening()
        show(platform = testPlatform(cardTapOpening = opening))

        rule.onNodeWithText(string(Res.string.settings_open_on_tap)).performScrollTo().assertIsOff().performClick().assertIsOn()
        assertEquals(true, opening.isEnabled)
        rule.onNodeWithText(string(Res.string.settings_open_on_tap)).performClick().assertIsOff()
        assertEquals(false, opening.isEnabled)
    }

    @Test
    fun openingOnATapStaysOffWhileTheSystemForbidsIt() {
        show(platform = testPlatform(cardTapOpening = FakeCardTapOpening(isAllowedBySystem = false)))

        rule.onNodeWithText(string(Res.string.settings_open_on_tap)).performScrollTo().performClick().assertIsOff()
    }

    @Test
    fun openingOnATapIsNotOfferedWhereThePlatformCannot() {
        show(platform = testPlatform(cardTapOpening = FakeCardTapOpening(isSupported = false)))

        rule.onNodeWithText(string(Res.string.settings_open_on_tap)).assertDoesNotExist()
    }

    @Test
    fun quickAccessIsLeftOutWhenItHasNothingToOffer() {
        show(platform = testPlatform(FakeWidgetPinner(isSupported = false), FakeCardTapOpening(isSupported = false)))

        rule.onNodeWithText(string(Res.string.settings_quick_access_section)).assertDoesNotExist()
    }

    @Test
    fun openingSettingsIsAnnouncedAndItsTitleIsAHeading() {
        show()

        val title = string(Res.string.settings_title)
        rule.onNode(SemanticsMatcher.expectValue(SemanticsProperties.PaneTitle, title)).assertExists()
        rule.onNodeWithText(title).assert(isHeading())
    }

    /** The body is centered there: the margins beside it scroll it too, and the title is on the line of its text. */
    @Test
    fun aWideWindowScrollsAtItsSidesAndLinesTheTitleUpWithTheText() {
        rule.setContent {
            CompositionLocalProvider(LocalPlatformServices provides testPlatform) {
                MenzomatTheme {
                    Box(Modifier.requiredWidth(1200.dp)) { SettingsScreen(SettingsUiState(), NoSettingsActions, onBack = {}) }
                }
            }
        }

        rule.onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange)).assertWidthIsEqualTo(1200.dp)
        val title = rule.onNodeWithText(string(Res.string.settings_title)).getUnclippedBoundsInRoot()
        val text = rule.onNodeWithText(string(Res.string.settings_theme_section)).getUnclippedBoundsInRoot()
        assertEquals(text.left.value, title.left.value, absoluteTolerance = 0.5f)
    }

    /** The title and the text under it, on a page [width] wide with a camera cutout at a side. */
    private fun titleAndText(width: Dp, cutoutLeft: Dp = 0.dp, cutoutRight: Dp = 0.dp): Pair<Dp, Dp> {
        rule.setContent {
            DeviceConfigurationOverride(DeviceConfigurationOverride.WindowSize(DpSize(width, 411.dp))) {
                // Inside, since a window that does not fit the screen is shown at another density.
                val cutout = with(LocalDensity.current) { Insets.of(cutoutLeft.roundToPx(), 0, cutoutRight.roundToPx(), 0) }
                val insets = WindowInsetsCompat.Builder().setInsets(WindowInsetsCompat.Type.displayCutout(), cutout).build()
                DeviceConfigurationOverride(DeviceConfigurationOverride.WindowInsets(insets)) {
                    CompositionLocalProvider(LocalPlatformServices provides testPlatform) {
                        MenzomatTheme { SettingsScreen(SettingsUiState(), NoSettingsActions, onBack = {}) }
                    }
                }
            }
        }
        val title = rule.onNodeWithText(string(Res.string.settings_title)).getUnclippedBoundsInRoot()
        val text = rule.onNodeWithText(string(Res.string.settings_profile_section)).getUnclippedBoundsInRoot()
        return title.left to text.left
    }

    private fun assertInLine(titleAndText: Pair<Dp, Dp>) =
        assertEquals(titleAndText.second.value, titleAndText.first.value, absoluteTolerance = 0.5f)

    @Test
    fun onItsSideTheTitleIsInLineWithTheTextWithTheCutoutAtTheEnd() = assertInLine(titleAndText(914.dp, cutoutRight = 50.dp))

    @Test
    fun onItsSideTheTitleIsInLineWithTheTextWithTheCutoutAtTheStart() = assertInLine(titleAndText(914.dp, cutoutLeft = 50.dp))

    /** The text starts under the arrow there, so the title keeps Material's distance from it. */
    @Test
    fun uprightTheTitleIsAfterTheArrow() = assertEquals(56f, titleAndText(411.dp).first.value, absoluteTolerance = 0.5f)
}
