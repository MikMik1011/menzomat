package st.misa.menzomat.card.domain.model

import kotlinx.datetime.YearMonth
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class MealsLeftToBuyTest {
    private val month = YearMonth(2026, 11)
    private val meals = MealBalance(breakfast = 3, lunch = 10, dinner = 7)
    private val leftToBuy = MealBalance(breakfast = 28, lunch = 21, dinner = 24)
    private val card = StudentCard(balanceMonth = month, meals = meals, mealsLeftToBuy = leftToBuy)

    @Test
    fun `what is left to buy is shown in the month of the card`() {
        assertEquals(leftToBuy, mealsLeftToBuy(card, MealsToday.Current(month, meals)))
    }

    @Test
    fun `what is left to buy is shown on a card without meals`() {
        assertEquals(leftToBuy, mealsLeftToBuy(card.copy(meals = null), mealsToday = null))
    }

    @Test
    fun `nothing left to buy is still shown`() {
        val everythingBought = card.copy(mealsLeftToBuy = MealBalance.NONE)
        assertEquals(MealBalance.NONE, mealsLeftToBuy(everythingBought, MealsToday.Current(month, meals)))
    }

    @Test
    fun `after the month of the card nothing says what is left to buy`() {
        val next = YearMonth(2026, 12)
        listOf(MealsToday.CarriedOver(next, meals), MealsToday.BoughtAhead(next, meals), MealsToday.Expired(month, meals))
            .forEach { assertNull(mealsLeftToBuy(card, it), "$it") }
    }
}
