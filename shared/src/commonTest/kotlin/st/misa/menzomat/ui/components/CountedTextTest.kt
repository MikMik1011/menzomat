package st.misa.menzomat.ui.components

import kotlin.test.Test
import kotlin.test.assertEquals

class CountedTextTest {
    private fun countsWithOne(rule: String) = (0..122).filter { takesOne(rule, it) }

    @Test
    fun `serbian counts by the last digit except the teens`() {
        assertEquals(listOf(1, 21, 31, 41, 51, 61, 71, 81, 91, 101, 121), countsWithOne("sr"))
    }

    @Test
    fun `english has one form for one and another for the rest`() {
        assertEquals(listOf(1), countsWithOne("en"))
    }
}
