package st.misa.menzomat

import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.SaveableStateHolder
import kotlin.test.Test
import kotlin.test.assertEquals

class MainTabsTest {
    private class FakeSavedStates : SaveableStateHolder {
        val forgotten = mutableListOf<Any>()

        @Composable
        override fun SaveableStateProvider(key: Any, content: @Composable () -> Unit) = content()
        override fun removeState(key: Any) { forgotten += key }
    }

    private val savedStates = FakeSavedStates()

    private fun tabs(shown: MainTab) = MainTabs(mutableStateOf(shown), savedStates)

    @Test
    fun `a tab the user picks is as they left it`() {
        val tabs = tabs(shown = MainTab.History)
        tabs.select(MainTab.Card)
        assertEquals(MainTab.Card, tabs.shown)
        assertEquals(emptyList(), savedStates.forgotten)
    }

    @Test
    fun `a tab with something new to see starts at the top`() {
        val tabs = tabs(shown = MainTab.History)
        tabs.showFromTop(MainTab.Card)
        assertEquals(MainTab.Card, tabs.shown)
        assertEquals(listOf<Any>(MainTab.Card), savedStates.forgotten)
    }

    @Test
    fun `a tab that is on screen already stays as it is`() {
        val tabs = tabs(shown = MainTab.Card)
        tabs.showFromTop(MainTab.Card)
        assertEquals(MainTab.Card, tabs.shown)
        assertEquals(emptyList(), savedStates.forgotten)
    }
}
