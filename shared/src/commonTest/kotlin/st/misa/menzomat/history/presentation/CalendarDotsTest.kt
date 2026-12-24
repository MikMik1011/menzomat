package st.misa.menzomat.history.presentation

import kotlinx.datetime.YearMonth
import st.misa.menzomat.card.domain.model.MealBalance
import st.misa.menzomat.history.domain.meals.CalendarDay
import st.misa.menzomat.history.domain.meals.MonthSummary
import st.misa.menzomat.history.presentation.components.mostDots
import kotlin.test.Test
import kotlin.test.assertEquals

class CalendarDotsTest {

    /** Five weeks, the first from Tuesday 1 December. */
    private fun december(vararg meals: Pair<Int, MealBalance>) = MonthSummary(
        month = YearMonth(2026, 12),
        days = YearMonth(2026, 12).days.map { CalendarDay(it, meals.toMap()[it.day] ?: MealBalance.NONE, emptySet(), false) },
        undated = emptyList(),
        total = MealBalance.NONE,
    )

    @Test
    fun `each week goes by its tallest day`() {
        val month = december(1 to MealBalance(0, 1, 0), 9 to MealBalance(1, 1, 2), 10 to MealBalance(1, 0, 0))
        assertEquals(listOf(1, 2, 0, 0, 0), mostDots(month))
    }

    @Test
    fun `no more dots are counted than are drawn`() {
        assertEquals(listOf(0, 0, 0, 0, 3), mostDots(december(31 to MealBalance(0, 0, 5))))
    }
}
