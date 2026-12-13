package st.misa.menzomat.widget

import org.jetbrains.compose.resources.getString
import st.misa.menzomat.card.domain.model.Meal
import st.misa.menzomat.card.domain.model.MealBalance
import st.misa.menzomat.shared.resources.Res
import st.misa.menzomat.shared.resources.cash_label
import st.misa.menzomat.shared.resources.cash_value
import st.misa.menzomat.shared.resources.meals_breakfast
import st.misa.menzomat.shared.resources.meals_dinner
import st.misa.menzomat.shared.resources.meals_left_to_buy
import st.misa.menzomat.shared.resources.meals_line
import st.misa.menzomat.shared.resources.meals_lunch
import st.misa.menzomat.shared.resources.meals_next_month
import st.misa.menzomat.shared.resources.prompt_title
import st.misa.menzomat.shared.resources.unrecognized_title

/**
 * The app's strings in the phone's language. Loaded before the widget is composed: the composable `stringResource`
 * is not safe inside Glance.
 */
internal class WidgetStrings(
    private val breakfast: String,
    private val lunch: String,
    private val dinner: String,
    val tapCard: String,
    val unrecognizedCard: String,
    private val cashLabel: String,
    private val cashTemplate: String,
    private val lineTemplate: String,
    private val leftToBuyTemplate: String,
    private val nextMonthTemplate: String,
) {
    fun mealName(meal: Meal): String = when (meal) {
        Meal.Breakfast -> breakfast
        Meal.Lunch -> lunch
        Meal.Dinner -> dinner
    }

    /** "1250 RSD", as the app writes it. */
    fun cashValue(rsd: Int): String = cashTemplate.replace(AMOUNT, rsd.toString())

    /** What a screen reader says for the pill, always with the currency. */
    fun cashDescription(rsd: Int): String = "$cashLabel: ${cashValue(rsd)}"

    /** What a screen reader says for the left-to-buy row: "Left to buy: Breakfast 3 · Lunch 4 · Dinner 6". */
    fun leftToBuyDescription(meals: MealBalance): String = leftToBuyTemplate.replace(AMOUNT, mealsLine(meals))

    /** The same for one meal's count: "Left to buy: 4". */
    fun leftToBuyDescription(count: Int): String = leftToBuyTemplate.replace(AMOUNT, count.toString())

    /** The same for the next-month row. */
    fun nextMonthDescription(meals: MealBalance): String = nextMonthTemplate.replace(AMOUNT, mealsLine(meals))

    /** The same for one meal's count: "For next month: 22". */
    fun nextMonthDescription(count: Int): String = nextMonthTemplate.replace(AMOUNT, count.toString())

    private fun mealsLine(meals: MealBalance): String = lineTemplate
        .replace(BREAKFAST, meals.breakfast.toString())
        .replace(LUNCH, meals.lunch.toString())
        .replace(DINNER, meals.dinner.toString())

    companion object {
        /** Stand in for the numbers, which can change while the widget is shown. */
        private const val AMOUNT = "\u0000"
        private const val BREAKFAST = "\u0001"
        private const val LUNCH = "\u0002"
        private const val DINNER = "\u0003"

        suspend fun load() = WidgetStrings(
            breakfast = getString(Res.string.meals_breakfast),
            lunch = getString(Res.string.meals_lunch),
            dinner = getString(Res.string.meals_dinner),
            tapCard = getString(Res.string.prompt_title),
            unrecognizedCard = getString(Res.string.unrecognized_title),
            cashLabel = getString(Res.string.cash_label),
            cashTemplate = getString(Res.string.cash_value, AMOUNT),
            lineTemplate = getString(Res.string.meals_line, BREAKFAST, LUNCH, DINNER),
            leftToBuyTemplate = getString(Res.string.meals_left_to_buy, AMOUNT),
            nextMonthTemplate = getString(Res.string.meals_next_month, AMOUNT),
        )
    }
}
