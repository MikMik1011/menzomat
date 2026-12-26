package st.misa.menzomat

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.TouchInjectionScope
import androidx.compose.ui.test.WindowSize
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import kotlin.test.assertFalse
import kotlinx.coroutines.runBlocking
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString
import org.junit.Rule
import org.junit.Test
import st.misa.menzomat.shared.resources.Res
import st.misa.menzomat.shared.resources.nav_card
import st.misa.menzomat.shared.resources.nav_history
import st.misa.menzomat.ui.theme.LocalReducedMotion
import st.misa.menzomat.ui.theme.MenzomatTheme
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class MainNavigationTest {
    @get:Rule
    val rule = createComposeRule()

    private fun string(res: StringResource): String = runBlocking { getString(res) }

    private lateinit var tabs: MainTabs

    private fun show(windowSize: DpSize? = null, content: @Composable (MainTab) -> Unit) = rule.setContent {
        val navigation = @Composable {
            tabs = rememberMainTabs()
            MenzomatTheme { MainNavigation(tabs, content) }
        }
        if (windowSize == null) {
            navigation()
        } else {
            DeviceConfigurationOverride(DeviceConfigurationOverride.WindowSize(windowSize), navigation)
        }
    }

    private fun tab(name: StringResource) = rule.onNodeWithText(string(name))

    @Test
    fun bothTabsAreShownAndTheOtherCanBeSelected() {
        show { Text("content of $it") }

        rule.onNodeWithText("content of Card").assertIsDisplayed()
        tab(Res.string.nav_card).assertIsDisplayed().assertIsSelected()
        tab(Res.string.nav_history).assertIsDisplayed().assertIsNotSelected().performClick()

        rule.onNodeWithText("content of History").assertIsDisplayed()
        tab(Res.string.nav_card).assertIsNotSelected()
        tab(Res.string.nav_history).assertIsSelected()
    }

    /** The first line is out of sight once the last one was scrolled to. */
    @Composable
    private fun LongPage(tab: MainTab) {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            Text("top of $tab")
            Spacer(Modifier.height(3000.dp))
            Text("end of $tab")
        }
    }

    @Test
    fun aTabTheUserPicksIsWhereTheyLeftIt() {
        show { LongPage(it) }
        rule.onNodeWithText("end of Card").performScrollTo()

        tab(Res.string.nav_history).performClick()
        rule.onNodeWithText("top of History").assertIsDisplayed()
        tab(Res.string.nav_card).performClick()

        rule.onNodeWithText("end of Card").assertIsDisplayed()
    }

    @Test
    fun aTabWithSomethingNewToSeeStartsAtTheTop() {
        show { LongPage(it) }
        rule.onNodeWithText("end of Card").performScrollTo()
        tab(Res.string.nav_history).performClick()

        rule.runOnIdle { tabs.showFromTop(MainTab.Card) }

        rule.onNodeWithText("top of Card").assertIsDisplayed()
    }

    @Test
    fun aSwipeGoesToTheTabBesideAndBack() {
        show { LongPage(it) }
        rule.onNodeWithText("end of Card").performScrollTo()

        rule.onRoot().performTouchInput { swipeLeft() }
        rule.onNodeWithText("top of History").assertIsDisplayed()
        rule.onNodeWithText("end of Card").assertDoesNotExist()
        tab(Res.string.nav_history).assertIsSelected()

        // Past the last tab there is nothing to go to.
        rule.onRoot().performTouchInput { swipeLeft() }
        tab(Res.string.nav_history).assertIsSelected()

        rule.onRoot().performTouchInput { swipeRight() }
        rule.onNodeWithText("end of Card").assertIsDisplayed()
        tab(Res.string.nav_card).assertIsSelected()
    }

    @Test
    fun aFlickPastTheLastTabDoesNotCostTheNextOne() {
        show { Text("content of $it") }
        fun flick(by: Float) = rule.onRoot().performTouchInput {
            swipe(center - Offset(by * width / 2, 0f), center + Offset(by * width / 2, 0f), durationMillis = 100)
        }

        repeat(3) {
            flick(0.3f)
            flick(-0.3f)
            tab(Res.string.nav_history).assertIsSelected()
            flick(-0.3f)
            flick(0.3f)
            tab(Res.string.nav_card).assertIsSelected()
        }
    }

    @Test
    fun aShortDragLeavesTheTabAsItIs() {
        show { Text("content of $it") }

        rule.onRoot().performTouchInput {
            down(center)
            repeat(10) { moveBy(Offset(-width / 50f, 0f), delayMillis = 50) }
            // At rest before it is let go, so it is no fling.
            advanceEventTime(500)
            up()
        }

        rule.onNodeWithText("content of Card").assertIsDisplayed()
        tab(Res.string.nav_card).assertIsSelected()
    }

    /** The pager keeps the page beside such a swipe, where it could not start anew and would still open its dialogs. */
    @Test
    fun aTabIsGoneAfterASwipeToItThatWasLetGoEarly() {
        show { LongPage(it) }
        rule.onNodeWithText("end of Card").performScrollTo()
        rule.onRoot().performTouchInput { swipeLeft() }
        rule.onNodeWithText("top of History").assertIsDisplayed()

        rule.onRoot().performTouchInput {
            down(center)
            repeat(10) { moveBy(Offset(width / 50f, 0f), delayMillis = 50) }
            advanceEventTime(500)
            up()
        }
        rule.onNodeWithText("end of Card").assertDoesNotExist()

        rule.runOnIdle { tabs.showFromTop(MainTab.Card) }
        rule.onNodeWithText("top of Card").assertIsDisplayed()
    }

    @Test
    fun aTabIsMovingWhileSomethingInsidePassesADragOn() {
        show { Text("content of $it", Modifier.horizontalScroll(rememberScrollState())) }

        rule.onNodeWithText("content of Card").performTouchInput {
            down(center)
            repeat(5) { moveBy(Offset(-40f, 0f)) }
        }
        rule.runOnIdle { assertTrue(tabs.isMoving) }
        rule.onNodeWithText("content of Card").performTouchInput { up() }
        rule.runOnIdle { assertFalse(tabs.isMoving) }
    }

    /**
     * Swipes to History and, while it is still on its way there, puts a finger down and moves it so far at once that the
     * content takes the drag over from the tabs.
     */
    private fun TouchInjectionScope.catchHistoryOnItsWay(direction: Offset) {
        swipe(center + Offset(width * 0.2f, 0f), center - Offset(width * 0.2f, 0f), durationMillis = 100)
        advanceEventTime(100)
        down(center)
        moveBy(direction * viewConfiguration.touchSlop * 2f)
    }

    @Test
    fun aDragFromInsideThatCatchesATabOnItsWayHoldsIt() {
        show { Text("content of $it", Modifier.fillMaxSize().horizontalScroll(rememberScrollState())) }
        rule.mainClock.autoAdvance = false
        fun left() = rule.onNodeWithText("content of History").getUnclippedBoundsInRoot().left

        rule.onRoot().performTouchInput {
            catchHistoryOnItsWay(Offset(1f, 0f))
            moveBy(Offset(10f, 0f))
        }
        val before = left()
        rule.onRoot().performTouchInput { repeat(10) { moveBy(Offset(10f, 0f)) } }

        val moved = with(rule.density) { (left() - before).toPx() }
        assertTrue(moved in 99f..101f, "the finger moved 100 px and the tab $moved px")
    }

    @Test
    fun aTabCaughtOnItsWayByAScrollDownStillGetsThere() {
        show { tab ->
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                Text("top of $tab")
                Spacer(Modifier.height(3000.dp))
            }
        }
        rule.mainClock.autoAdvance = false

        // The finger stays down.
        rule.onRoot().performTouchInput {
            catchHistoryOnItsWay(Offset(0f, -1f))
            repeat(20) { moveBy(Offset(0f, -10f), delayMillis = 50) }
        }

        assertFalse(tabs.isMoving)
        tab(Res.string.nav_history).assertIsSelected()
        rule.onNodeWithText("top of History").assertIsNotDisplayed()
    }

    @Test
    fun flingingALineToItsEndDoesNotLeaveTheTab() {
        show { tab ->
            Row(Modifier.testTag("line of $tab").horizontalScroll(rememberScrollState())) {
                Text("start of $tab")
                Spacer(Modifier.width(600.dp))
                Text("end of $tab")
            }
        }

        // More than enough speed to reach the end, let go before it.
        rule.onNodeWithTag("line of Card").performTouchInput { swipeLeft(startX = centerX, endX = centerX - 200f, durationMillis = 60) }

        rule.onNodeWithText("end of Card").assertIsDisplayed()
        tab(Res.string.nav_card).assertIsSelected()
    }

    /** A page of one color, so that how much of it is there can be seen. */
    private fun showColoredPages(reducedMotion: Boolean = false, jumpAtOnceTo: MainTab? = null) = rule.setContent {
        tabs = rememberMainTabs()
        LaunchedEffect(Unit) { jumpAtOnceTo?.let(tabs::select) }
        MenzomatTheme {
            CompositionLocalProvider(LocalReducedMotion provides reducedMotion) {
                MainNavigation(tabs) { Box(Modifier.fillMaxSize().background(if (it == MainTab.Card) Color.Red else Color.Blue)) }
            }
        }
    }

    private fun colorInTheMiddle(): Color = rule.onRoot().captureToImage().let { it.toPixelMap()[it.width / 2, it.height / 2] }

    @Test
    fun aPickedTabFadesIn() {
        showColoredPages()
        rule.mainClock.autoAdvance = false

        tab(Res.string.nav_history).performClick()
        // Not in its full color in any of the first frames, which would be a flash before the fade.
        repeat(5) { frame ->
            rule.mainClock.advanceTimeByFrame()
            assertNotEquals(Color.Blue, colorInTheMiddle(), "frame $frame")
        }
        rule.mainClock.advanceTimeBy(2000)
        assertEquals(Color.Blue, colorInTheMiddle())
    }

    /** As a card that is read while the app opens. */
    @Test
    fun aTabPickedWhileTheScreenIsStartingIsShownToo() {
        showColoredPages(jumpAtOnceTo = MainTab.History)

        rule.waitForIdle()
        assertEquals(Color.Blue, colorInTheMiddle())
    }

    @Test
    fun aPickedTabIsThereAtOnceWithoutAnimations() {
        showColoredPages(reducedMotion = true)
        rule.mainClock.autoAdvance = false

        tab(Res.string.nav_history).performClick()
        rule.mainClock.advanceTimeBy(32)

        assertEquals(Color.Blue, colorInTheMiddle())
    }

    @Test
    fun aTabThatIsAlreadyShownDoesNotFade() {
        showColoredPages()
        rule.mainClock.autoAdvance = false

        tab(Res.string.nav_card).performClick()
        rule.mainClock.advanceTimeBy(32)

        assertEquals(Color.Red, colorInTheMiddle())
    }

    @Test
    fun aSwipedTabSlidesInWithoutAFade() {
        showColoredPages()

        rule.onRoot().performTouchInput {
            down(center)
            repeat(6) { moveBy(Offset(-width / 10f, 0f), delayMillis = 50) }
        }

        assertEquals(Color.Blue, colorInTheMiddle())
        rule.onRoot().performTouchInput { up() }
    }

    @Test
    fun aNarrowWindowHasTheTabsInABarUnderTheContent() {
        show(DpSize(400.dp, 800.dp)) { Box(Modifier.fillMaxSize().testTag("page")) { Text("content") } }

        val content = rule.onNodeWithText("content").getUnclippedBoundsInRoot()
        val card = tab(Res.string.nav_card).getUnclippedBoundsInRoot()
        val history = tab(Res.string.nav_history).getUnclippedBoundsInRoot()
        assertTrue(card.top >= content.bottom, "$card is not under $content")
        assertTrue(history.left >= card.right, "$history is not beside $card")
        // Material's short bar, which leaves the page 16dp more than the one before it.
        assertEquals(64.dp, rule.onRoot().getUnclippedBoundsInRoot().bottom - rule.onNodeWithTag("page").getUnclippedBoundsInRoot().bottom)
    }

    @Test
    fun aWideWindowHasTheTabsInARailBesideTheContent() {
        show(DpSize(800.dp, 400.dp)) { Text("content") }

        val content = rule.onNodeWithText("content").getUnclippedBoundsInRoot()
        val card = tab(Res.string.nav_card).getUnclippedBoundsInRoot()
        val history = tab(Res.string.nav_history).getUnclippedBoundsInRoot()
        assertTrue(card.right <= content.left, "$card is not beside $content")
        assertTrue(history.top >= card.bottom, "$history is not under $card")
    }
}
