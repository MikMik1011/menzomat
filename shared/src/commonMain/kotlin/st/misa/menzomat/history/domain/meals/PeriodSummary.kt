package st.misa.menzomat.history.domain.meals

import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.yearMonth
import st.misa.menzomat.card.domain.model.Meal
import st.misa.menzomat.card.domain.model.MealBalance
import st.misa.menzomat.card.domain.model.get

sealed interface PeriodSummary {
    /** Undated meals are in the total of the month their days end in. */
    val total: MealBalance
    val isEmpty: Boolean
}

data class CalendarDay(
    val date: LocalDate,
    val meals: MealBalance,
    /** Shown as hollow gray dots: missing from [meals] and not possible that day. Empty on a day without meals. */
    val notEaten: Set<Meal>,
    /** Part of an undated range, so it carries the band. */
    val isUndated: Boolean,
)

data class MonthSummary(
    val month: YearMonth,
    /** Every day of the month. */
    val days: List<CalendarDay>,
    /** Every undated range with a day in the month. */
    val undated: List<MealRecord>,
    override val total: MealBalance,
) : PeriodSummary {
    override val isEmpty: Boolean get() = total.isEmpty && undated.isEmpty()
}

data class YearSummary(
    val year: Int,
    /** The total of each of the twelve months. */
    val months: List<MealBalance>,
    override val total: MealBalance,
) : PeriodSummary {
    override val isEmpty: Boolean get() = total.isEmpty
}

fun MealHistory.summaryOf(month: YearMonth): MonthSummary {
    val inMonth = records.filter { it.days.start <= month.lastDay && it.days.endInclusive >= month.firstDay }
    val (dated, undated) = inMonth.partition { it.isDated }
    val days = month.days.map { date ->
        val meals = dated.filter { date in it.days }.map { it.meals }.sum()
        CalendarDay(
            date = date,
            meals = meals,
            notEaten = if (meals.isEmpty) emptySet() else mealsNotEaten(date, meals),
            isUndated = undated.any { date in it.days },
        )
    }
    return MonthSummary(month, days, undated, totalOf(month))
}

fun MealHistory.summaryOf(year: Int): YearSummary {
    val months = (1..12).map { totalOf(YearMonth(year, it)) }
    return YearSummary(year, months, months.sum())
}

private fun MealHistory.mealsNotEaten(date: LocalDate, meals: MealBalance): Set<Meal> =
    Meal.entries.filter { meal -> meals[meal] == 0 && possible.none { it.meal == meal && date in it.days } }.toSet()

private fun MealHistory.totalOf(month: YearMonth): MealBalance =
    records.filter { it.days.endInclusive.yearMonth == month }.map { it.meals }.sum()

private fun List<MealBalance>.sum(): MealBalance = fold(MealBalance.NONE, MealBalance::plus)

/** Rows of seven from Monday, null outside the month. */
fun calendarWeeks(month: YearMonth): List<List<LocalDate?>> {
    val before = List(month.firstDay.dayOfWeek.isoDayNumber - 1) { null }
    return (before + month.days).chunked(7) { week -> week + List(7 - week.size) { null } }
}
