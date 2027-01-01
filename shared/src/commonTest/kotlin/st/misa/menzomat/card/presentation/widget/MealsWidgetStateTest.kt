package st.misa.menzomat.card.presentation.widget

import kotlinx.coroutines.flow.emptyFlow
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.YearMonth
import st.misa.menzomat.card.domain.model.Meal
import st.misa.menzomat.card.domain.model.MealBalance
import st.misa.menzomat.card.domain.model.MealSchedule
import st.misa.menzomat.card.domain.model.ProfileSelection
import st.misa.menzomat.card.domain.model.ServingWindow
import st.misa.menzomat.card.domain.model.StudentCard
import st.misa.menzomat.card.domain.model.UpcomingMeal
import st.misa.menzomat.card.domain.profile.CardProfile
import st.misa.menzomat.card.domain.profile.DecodedDump
import st.misa.menzomat.card.domain.profile.ProfileRegistry
import st.misa.menzomat.card.domain.profile.ProfileResolver
import st.misa.menzomat.card.domain.profile.StoredCardDecoder
import st.misa.menzomat.core.domain.desfire.Aid
import st.misa.menzomat.core.domain.desfire.AppDump
import st.misa.menzomat.core.domain.desfire.CardDump
import st.misa.menzomat.fake.FakeSettingsRepository
import st.misa.menzomat.fake.StubProfile
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull

class MealsWidgetStateTest {
    private val dump = CardDump("04AA", 0, listOf(AppDump(Aid(13))))
    private val december = YearMonth(2026, 12)
    private val meals = MealBalance(breakfast = 12, lunch = 18, dinner = 9)
    private val card = StudentCard(balanceMonth = december, meals = meals, cashBalanceRsd = 1250)

    // 14 December 2026 is a Monday.
    private val mondayNoon = LocalDateTime(2026, 12, 14, 12, 0)

    private fun decode(profile: CardProfile): DecodedDump =
        StoredCardDecoder(emptyFlow(), FakeSettingsRepository(), ProfileResolver(ProfileRegistry(listOf(profile))))
            .decode(dump, ProfileSelection.Auto)

    private fun state(
        card: StudentCard = this.card,
        now: LocalDateTime = mondayNoon,
        schedule: MealSchedule? = null,
        carriesMealsOver: Boolean = false,
        nextMonthOnSaleFrom: Int? = null,
    ) = mealsWidgetState(decode(StubProfile("a", 80, schedule, card, carriesMealsOver, nextMonthOnSaleFrom = nextMonthOnSaleFrom)), now)

    @Test
    fun `no stored card asks for a tap`() {
        assertEquals(MealsWidgetState.NoCard, mealsWidgetState(null, mondayNoon))
    }

    @Test
    fun `a card no profile recognizes says so`() {
        assertEquals(MealsWidgetState.Unrecognized, mealsWidgetState(decode(StubProfile("a", 0)), mondayNoon))
    }

    @Test
    fun `a recognized card without meal balances counts as unrecognized`() {
        assertEquals(MealsWidgetState.Unrecognized, state(card.copy(meals = null)))
    }

    @Test
    fun `a recognized card shows its month meals and cash`() {
        val state = assertIs<MealsWidgetState.Meals>(state())
        assertEquals(december, state.balanceMonth)
        assertEquals(meals, state.meals)
        assertEquals(1250, state.cashRsd)
        assertEquals(false, state.isExpired)
    }

    @Test
    fun `a card shows the meals left to buy and those for next month`() {
        val leftToBuy = MealBalance(breakfast = 3, lunch = 4, dinner = 6)
        val nextMonth = MealBalance(breakfast = 0, lunch = 10, dinner = 0)
        val state = assertIs<MealsWidgetState.Meals>(state(card.copy(mealsLeftToBuy = leftToBuy, nextMonthMeals = nextMonth)))
        assertEquals(leftToBuy, state.mealsLeftToBuy)
        assertEquals(nextMonth, state.nextMonthMeals)
    }

    @Test
    fun `an empty next month is left out as in the app`() {
        val empty = MealBalance(breakfast = 0, lunch = 0, dinner = 0)
        val state = assertIs<MealsWidgetState.Meals>(state(card.copy(mealsLeftToBuy = empty, nextMonthMeals = empty)))
        assertEquals(empty, state.mealsLeftToBuy)
        assertNull(state.nextMonthMeals)
    }

    @Test
    fun `an empty next month is shown once its meals are on sale as in the app`() {
        val state = state(card.copy(nextMonthMeals = MealBalance.NONE), now = LocalDateTime(2026, 12, 27, 0, 0), nextMonthOnSaleFrom = 27)
        assertEquals(MealBalance.NONE, meals(state).nextMonthMeals)
    }

    @Test
    fun `the widget refreshes at midnight when the next month goes on sale`() {
        val evening = LocalDateTime(2026, 12, 26, 21, 0)
        val empty = card.copy(nextMonthMeals = MealBalance.NONE)
        assertEquals(LocalDateTime(2026, 12, 27, 0, 0), state(empty, evening, nextMonthOnSaleFrom = 27).refreshAt(evening))
    }

    @Test
    fun `the widget does not wait for a sale that changes nothing on it`() {
        val evening = LocalDateTime(2026, 12, 26, 21, 0)
        val bought = card.copy(nextMonthMeals = MealBalance(breakfast = 0, lunch = 10, dinner = 0))
        val withoutRule = state(bought, evening).refreshAt(evening)
        assertEquals(withoutRule, state(bought, evening, nextMonthOnSaleFrom = 27).refreshAt(evening))
        assertEquals(withoutRule, state(card, evening, nextMonthOnSaleFrom = 27).refreshAt(evening))
    }

    @Test
    fun `the widget does not wait for a sale on a day the month does not have`() {
        val evening = LocalDateTime(2027, 2, 10, 21, 0)
        val empty = card.copy(balanceMonth = YearMonth(2027, 2), nextMonthMeals = MealBalance.NONE)
        assertEquals(state(empty, evening).refreshAt(evening), state(empty, evening, nextMonthOnSaleFrom = 30).refreshAt(evening))
    }

    @Test
    fun `the next meal follows the profile hours`() {
        val lateLunch = ServingWindow(LocalTime(11, 0), LocalTime(16, 0))
        val schedule = MealSchedule.DEFAULT.copy(lunch = lateLunch)
        val now = LocalDateTime(2026, 12, 14, 15, 30)
        assertEquals(UpcomingMeal(Meal.Lunch, LocalDateTime(2026, 12, 14, 16, 0)), meals(state(now = now, schedule = schedule)).nextMeal)
    }

    @Test
    fun `a profile without hours uses the default ones`() {
        val now = LocalDateTime(2026, 12, 14, 15, 30)
        assertEquals(Meal.Dinner, meals(state(now = now)).nextMeal?.meal)
    }

    @Test
    fun `meals expire when their month has passed`() {
        assertEquals(true, meals(state(now = LocalDateTime(2027, 1, 1, 0, 0))).isExpired)
    }

    @Test
    fun `carried over meals count for the next month with those bought ahead`() {
        val boughtAhead = MealBalance(breakfast = 0, lunch = 10, dinner = 0)
        val leftToBuy = MealBalance(breakfast = 3, lunch = 4, dinner = 6)
        val carried = card.copy(mealsLeftToBuy = leftToBuy, nextMonthMeals = boughtAhead)
        val state = meals(state(carried, now = LocalDateTime(2027, 1, 10, 12, 0), carriesMealsOver = true))
        assertEquals(YearMonth(2027, 1), state.balanceMonth)
        assertEquals(MealBalance(breakfast = 12, lunch = 28, dinner = 9), state.meals)
        assertEquals(false, state.isExpired)
        assertNull(state.mealsLeftToBuy)
        assertNull(state.nextMonthMeals)
    }

    @Test
    fun `without carry over meals bought ahead count for the next month`() {
        val boughtAhead = MealBalance(breakfast = 0, lunch = 20, dinner = 0)
        val card = card.copy(mealsLeftToBuy = MealBalance(breakfast = 3, lunch = 4, dinner = 6), nextMonthMeals = boughtAhead)
        val state = meals(state(card, now = LocalDateTime(2027, 1, 10, 12, 0)))
        assertEquals(YearMonth(2027, 1), state.balanceMonth)
        assertEquals(boughtAhead, state.meals)
        assertEquals(false, state.isExpired)
        assertNull(state.mealsLeftToBuy)
        assertNull(state.nextMonthMeals)
    }

    @Test
    fun `carried over meals expire a month later`() {
        val state = meals(state(now = LocalDateTime(2027, 2, 1, 0, 0), carriesMealsOver = true))
        assertEquals(december, state.balanceMonth)
        assertEquals(true, state.isExpired)
    }

    @Test
    fun `meals have not expired in the last minute of their month`() {
        assertEquals(false, meals(state(now = LocalDateTime(2026, 12, 31, 23, 59))).isExpired)
    }

    @Test
    fun `meals of a card without a month never expire`() {
        val state = meals(state(card.copy(balanceMonth = null)))
        assertNull(state.balanceMonth)
        assertEquals(false, state.isExpired)
    }

    @Test
    fun `the widget refreshes when the shown meal is no longer served`() {
        assertEquals(LocalDateTime(2026, 12, 14, 15, 0), state().refreshAt(mondayNoon))
    }

    @Test
    fun `the widget refreshes at midnight when a new month starts first`() {
        val lastEvening = LocalDateTime(2026, 12, 31, 21, 0)
        assertEquals(LocalDateTime(2027, 1, 1, 0, 0), state(now = lastEvening).refreshAt(lastEvening))
    }

    @Test
    fun `nothing on the widget depends on the clock without a card`() {
        assertNull(MealsWidgetState.NoCard.refreshAt(mondayNoon))
        assertNull(MealsWidgetState.Unrecognized.refreshAt(mondayNoon))
    }

    private fun meals(state: MealsWidgetState) = assertIs<MealsWidgetState.Meals>(state)
}
