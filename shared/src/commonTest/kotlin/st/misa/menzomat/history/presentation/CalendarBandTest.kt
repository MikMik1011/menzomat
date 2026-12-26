package st.misa.menzomat.history.presentation

import kotlinx.datetime.LocalDate
import st.misa.menzomat.history.presentation.components.bandEnds
import kotlin.test.Test
import kotlin.test.assertEquals

class CalendarBandTest {
    private fun day(day: Int) = LocalDate(2026, 12, day)
    private val lastOfNovember = LocalDate(2026, 11, 30)
    private val streak = lastOfNovember..day(9)

    @Test
    fun `a band is rounded where its streak starts and ends`() {
        assertEquals(true to false, bandEnds(lastOfNovember, streak))
        assertEquals(false to true, bandEnds(day(9), streak))
    }

    @Test
    fun `a band goes on over the end of a month and of a week`() {
        listOf(1, 6, 7).forEach { assertEquals(false to false, bandEnds(day(it), streak), "on the $it") }
    }

    @Test
    fun `a streak of one day is rounded on both sides`() {
        assertEquals(true to true, bandEnds(day(9), day(9)..day(9)))
    }
}
