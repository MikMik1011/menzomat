package st.misa.menzomat.card.domain.model

import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class NextMonthMealsTest {
    private val december = YearMonth(2026, 12)
    private val bought = MealBalance(breakfast = 0, lunch = 10, dinner = 0)

    private fun nextMonth(card: StudentCard, onSaleFrom: Int?, today: LocalDate) =
        nextMonthMeals(card, mealsToday(card, carriesOver = false, today), onSaleFrom, today)

    private fun card(nextMonth: MealBalance?) =
        StudentCard(balanceMonth = december, meals = MealBalance(3, 10, 7), nextMonthMeals = nextMonth)

    @Test
    fun `meals bought ahead are shown on any day of the month`() {
        assertEquals(bought, nextMonth(card(bought), onSaleFrom = 27, LocalDate(2026, 12, 5)))
        assertEquals(bought, nextMonth(card(bought), onSaleFrom = null, LocalDate(2026, 12, 5)))
    }

    @Test
    fun `an empty next month is hidden until its meals are on sale`() {
        assertNull(nextMonth(card(MealBalance.NONE), onSaleFrom = 27, LocalDate(2026, 12, 26)))
    }

    @Test
    fun `an empty next month is shown from the day its meals are on sale to the end of the month`() {
        assertEquals(MealBalance.NONE, nextMonth(card(MealBalance.NONE), onSaleFrom = 27, LocalDate(2026, 12, 27)))
        assertEquals(MealBalance.NONE, nextMonth(card(MealBalance.NONE), onSaleFrom = 27, LocalDate(2026, 12, 31)))
    }

    @Test
    fun `an empty next month stays hidden where it is not sold ahead`() {
        assertNull(nextMonth(card(MealBalance.NONE), onSaleFrom = null, LocalDate(2026, 12, 31)))
    }

    @Test
    fun `a next month the card does not hold is never shown`() {
        assertNull(nextMonth(card(null), onSaleFrom = 27, LocalDate(2026, 12, 31)))
    }

    @Test
    fun `next month is hidden once the month of the card has passed`() {
        assertNull(nextMonth(card(bought), onSaleFrom = 27, LocalDate(2027, 1, 27)))
        assertNull(nextMonth(card(MealBalance.NONE), onSaleFrom = 27, LocalDate(2027, 1, 27)))
    }

    @Test
    fun `next month is shown on a card with no meals to read`() {
        val card = card(bought).copy(meals = null)
        assertEquals(bought, nextMonth(card, onSaleFrom = 27, LocalDate(2026, 12, 5)))
    }
}
