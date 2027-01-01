package st.misa.menzomat.ui.components

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import org.junit.Rule
import org.junit.Test
import st.misa.menzomat.MainTab
import st.misa.menzomat.ui.theme.MenzomatTheme
import kotlin.test.assertEquals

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
}
