package st.misa.menzomat

import androidx.compose.foundation.clickable
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import kotlinx.coroutines.runBlocking
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString
import org.junit.Rule
import org.junit.Test
import st.misa.menzomat.shared.resources.Res
import st.misa.menzomat.shared.resources.nav_card
import st.misa.menzomat.shared.resources.nav_history
import st.misa.menzomat.ui.theme.MenzomatTheme
import kotlin.test.assertEquals

class MainNavigationTest {
    @get:Rule
    val rule = createComposeRule()

    private fun string(res: StringResource): String = runBlocking { getString(res) }

    @Test
    fun bothTabsAreShownAndSelectingReportsTheOther() {
        val selections = mutableListOf<MainTab>()
        rule.setContent {
            MenzomatTheme {
                MainNavigation(selected = MainTab.Card, onSelect = { selections += it }) { Text("content of $it") }
            }
        }

        rule.onNodeWithText("content of Card").assertIsDisplayed()
        rule.onNodeWithText(string(Res.string.nav_card)).assertIsDisplayed().assertIsSelected()
        rule.onNodeWithText(string(Res.string.nav_history)).assertIsDisplayed().assertIsNotSelected().performClick()
        assertEquals(listOf(MainTab.History), selections)
    }

    @Test
    fun aTabKeepsItsStateWhileAnotherIsShown() {
        var tab by mutableStateOf(MainTab.Card)
        rule.setContent {
            MenzomatTheme {
                MainNavigation(selected = tab, onSelect = { tab = it }) {
                    var taps by rememberSaveable { mutableIntStateOf(0) }
                    Text("$it tapped $taps", Modifier.clickable { taps++ })
                }
            }
        }

        rule.onNodeWithText("Card tapped 0").performClick()
        rule.onNodeWithText(string(Res.string.nav_history)).performClick()
        rule.onNodeWithText("History tapped 0").assertIsDisplayed()
        rule.onNodeWithText(string(Res.string.nav_card)).performClick()
        rule.onNodeWithText("Card tapped 1").assertIsDisplayed()
    }
}
