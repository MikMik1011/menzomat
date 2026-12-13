package st.misa.menzomat.card.domain.model

import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import kotlinx.datetime.plusMonth
import kotlinx.datetime.yearMonth

/** The card's meals as they stand on a given day, which may be after the month the card last recorded. */
sealed interface MealsToday {
    val meals: MealBalance

    /** The card's month is this month, or the card does not say which month it is. */
    data class Current(override val meals: MealBalance) : MealsToday

    /** Last month's meals, still valid this month, with any bought ahead for it. */
    data class CarriedOver(val from: YearMonth, override val meals: MealBalance) : MealsToday

    /** [month]'s meals, which no longer count. */
    data class Expired(val month: YearMonth, override val meals: MealBalance) : MealsToday
}

/**
 * The card's meals on [today]. Any use of the card, eating or buying, rewrites its month to the current one. Where
 * meals [carriesOver], those left at the end of a month still count through the next one, together with any bought
 * ahead for it, and expire once a whole month passes without the card being used. Elsewhere they expire with their
 * month. Null when the card holds no meals.
 */
fun mealsToday(card: StudentCard, carriesOver: Boolean, today: LocalDate): MealsToday? {
    val meals = card.meals ?: return null
    val month = card.balanceMonth ?: return MealsToday.Current(meals)
    val thisMonth = today.yearMonth
    return when {
        thisMonth <= month -> MealsToday.Current(meals)
        carriesOver && thisMonth == month.plusMonth() ->
            MealsToday.CarriedOver(from = month, meals = meals + (card.nextMonthMeals ?: MealBalance.NONE))
        else -> MealsToday.Expired(month, meals)
    }
}
