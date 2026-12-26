package st.misa.menzomat.history.presentation

import kotlinx.datetime.LocalDate
import st.misa.menzomat.card.domain.model.MealBalance
import st.misa.menzomat.history.domain.meals.UndatedLine
import st.misa.menzomat.history.presentation.components.bandEnds
import kotlin.test.Test
import kotlin.test.assertEquals

class CalendarBandTest {
    private fun day(day: Int) = LocalDate(2026, 12, day)
    private fun range(first: LocalDate, last: LocalDate, until: LocalDate = last) =
        UndatedLine(first..last, until, left = MealBalance(0, 1, 0), most = MealBalance(0, 2, 0))

    @Test
    fun `a band is rounded where its range begins and ends`() {
        val ranges = listOf(range(day(14), day(16)))
        assertEquals(true to false, bandEnds(day(14), ranges))
        assertEquals(false to false, bandEnds(day(15), ranges))
        assertEquals(false to true, bandEnds(day(16), ranges))
    }

    @Test
    fun `overlapping ranges share one band`() {
        val ranges = listOf(range(day(14), day(16)), range(day(16), day(18)))
        assertEquals(false to false, bandEnds(day(16), ranges))
        assertEquals(false to true, bandEnds(day(18), ranges))
    }

    @Test
    fun `ranges that only touch keep their own bands`() {
        val ranges = listOf(range(day(14), day(15)), range(day(16), day(17)))
        assertEquals(false to true, bandEnds(day(15), ranges))
        assertEquals(true to false, bandEnds(day(16), ranges))
    }

    @Test
    fun `a band that goes on in another month stays square there`() {
        val ranges = listOf(range(LocalDate(2026, 11, 30), day(2)))
        assertEquals(false to false, bandEnds(day(1), ranges))
    }

    @Test
    fun `a band reaches the first logged day its meals can be from`() {
        val ranges = listOf(range(day(1), day(8), until = day(9)))
        assertEquals(false to false, bandEnds(day(8), ranges))
        assertEquals(false to true, bandEnds(day(9), ranges))
    }
}
