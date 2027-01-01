package st.misa.menzomat.ui.components

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.WindowSize
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import org.junit.Rule
import org.junit.Test
import st.misa.menzomat.MainTab
import st.misa.menzomat.ui.theme.MenzomatTheme
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ConfirmDialogTest {
    @get:Rule
    val rule = createComposeRule()

    /** Stands in for large text on a phone on its side, since a dialog has a window of its own. */
    private val tooLong = "far more than fits ".repeat(400)

    @Test
    fun theButtonOfALongMessageStaysOnScreen() {
        var closed = 0
        rule.setContent {
            MenzomatTheme { MessageDialog(MainTab.History.icon, "title", tooLong, "Got it", onDismiss = { closed++ }) }
        }

        rule.onNodeWithText("title").performScrollTo().assertIsDisplayed()
        rule.onNodeWithText("Got it").assertIsDisplayed().performClick()
        assertEquals(1, closed)
    }

    @Test
    fun theAnswersToALongQuestionStayOnScreen() {
        val answers = mutableListOf<String>()
        rule.setContent {
            MenzomatTheme {
                ConfirmDialog(
                    MainTab.History.icon, tooLong, "Yes", "No",
                    onConfirm = { answers += "yes" }, onDismiss = { answers += "no" },
                )
            }
        }

        rule.onNodeWithText("Yes").assertIsDisplayed().performClick()
        rule.onNodeWithText("No").assertIsDisplayed().performClick()
        assertEquals(listOf("yes", "no"), answers)
    }

    @Test
    fun theContentIsUnderTheQuestionAndScrollsWithIt() {
        rule.setContent {
            MenzomatTheme {
                ConfirmDialog(MainTab.History.icon, tooLong, "Yes", "No", onConfirm = {}, onDismiss = {}, content = { Text("the content") })
            }
        }

        rule.onNodeWithText("the content").assertIsNotDisplayed().performScrollTo().assertIsDisplayed()
        rule.onNodeWithText("Yes").assertIsDisplayed()
    }

    /** Where the title starts in the dialog, in a window that is [height] high. */
    private fun titleTop(height: Dp, content: (@Composable () -> Unit)?): Dp {
        rule.setContent {
            DeviceConfigurationOverride(DeviceConfigurationOverride.WindowSize(DpSize(360.dp, height))) {
                MenzomatTheme { ConfirmDialog(MainTab.History.icon, "title", "Yes", "No", onConfirm = {}, onDismiss = {}, content = content) }
            }
        }
        return rule.onNodeWithText("title").getUnclippedBoundsInRoot().top
    }

    @Test
    fun onAPhoneOnItsSideTheIconMakesWayForTheContent() = assertTrue(titleTop(360.dp) { Text("the content") } < 64.dp)

    @Test
    fun theIconStaysOnAPhoneUpright() = assertTrue(titleTop(740.dp) { Text("the content") } > 64.dp)

    @Test
    fun theIconStaysWithoutContent() = assertTrue(titleTop(360.dp, content = null) > 64.dp)
}
