package st.misa.menzomat.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import org.junit.Rule
import org.junit.Test
import st.misa.menzomat.MainTab
import st.misa.menzomat.assertNoWordIsBroken
import st.misa.menzomat.ui.theme.MenzomatTheme
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class NoticeTest {
    @get:Rule
    val rule = createComposeRule()

    private val question = "Sačuvati karticu i obroke?"
    private val answer = "Sačuvaj odmah"
    private var clicks = 0

    private fun show(fontScale: Float) = rule.setContent {
        DeviceConfigurationOverride(DeviceConfigurationOverride.FontScale(fontScale)) {
            MenzomatTheme {
                Box(Modifier.requiredWidth(328.dp)) {
                    Notice(
                        question,
                        MainTab.History.icon,
                        NoticeTone.Neutral,
                        action = { NoticeTextAction(answer, onClick = { clicks++ }) },
                    )
                }
            }
        }
    }

    @Test
    fun theActionIsBesideTheTextWhenThereIsRoom() {
        show(fontScale = 1f)

        val text = rule.onNodeWithText(question).getUnclippedBoundsInRoot()
        val action = rule.onNodeWithText(answer).getUnclippedBoundsInRoot()
        assertTrue(action.left >= text.right, "$action is not beside $text")
        rule.assertNoWordIsBroken()
    }

    @Test
    fun theActionGoesUnderATextWithTooLittleRoomBesideIt() {
        show(fontScale = 2f)

        val text = rule.onNodeWithText(question).getUnclippedBoundsInRoot()
        val action = rule.onNodeWithText(answer).getUnclippedBoundsInRoot()
        assertTrue(action.top >= text.bottom, "$action is not under $text")
        rule.assertNoWordIsBroken()
        rule.onNodeWithText(answer).assertIsDisplayed().performClick()
        assertEquals(1, clicks)
    }
}
