package st.misa.menzomat.history.presentation

import st.misa.menzomat.ui.theme.yearShadeIndex
import kotlin.test.Test
import kotlin.test.assertEquals

class YearShadeTest {
    @Test
    fun `a fifth of the busiest month or less takes the first shade`() {
        assertEquals(0, yearShadeIndex(count = 1, highest = 20))
        assertEquals(0, yearShadeIndex(count = 4, highest = 20))
        assertEquals(1, yearShadeIndex(count = 5, highest = 20))
    }

    @Test
    fun `the busiest month takes the last shade`() {
        assertEquals(4, yearShadeIndex(count = 20, highest = 20))
        assertEquals(4, yearShadeIndex(count = 1, highest = 1))
    }

    @Test
    fun `a year without dated meals takes the first shade`() {
        assertEquals(0, yearShadeIndex(count = 0, highest = 0))
    }
}
