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
    val sources: DayMeals = DayMeals(),
    /** Undated meals that can be from this day. */
    val undated: MealBalance = MealBalance.NONE,
    /** The meals that may have been eaten this day without the app knowing. */
    val notKnown: Set<Meal> = emptySet(),
    val notes: Map<Meal, String> = emptyMap(),
) {
    val meals: MealBalance get() = sources.total

    /** Shown as hollow gray dots. Empty on a day without meals. */
    val notLogged: Set<Meal>
        get() = if (meals.isEmpty) emptySet() else Meal.entries.filter { meals[it] == 0 }.toSet()

    /** Has meals, none of them from a last transaction. */
    val isNotScanned: Boolean get() = !meals.isEmpty && sources.scanned.isEmpty

    /** The number of [meal] to keep when the student says [count], or null when it is what the app counts anyway. */
    fun numberToKeep(meal: Meal, count: Int): Int? = count.takeIf { it != sources.counted[meal] }
}

data class MonthSummary(
    val month: YearMonth,
    /** Every day of the month. */
    val days: List<CalendarDay>,
    /** The lines to show that have a day in the month. */
    val undated: List<UndatedLine>,
    /** The one still to be asked about, for this month. */
    val asked: UndatedLine? = null,
    override val total: MealBalance,
) : PeriodSummary {
    override val isEmpty: Boolean
        get() = days.all { it.meals.isEmpty } && undated.all { it.left.isEmpty }
}

data class YearSummary(
    val year: Int,
    /** The total of each of the twelve months. */
    val months: List<MealBalance>,
    override val total: MealBalance,
) : PeriodSummary {
    override val isEmpty: Boolean get() = total.isEmpty
}

fun MealDiary.summaryOf(month: YearMonth): MonthSummary {
    val days = month.days.map { date ->
        CalendarDay(
            date = date,
            sources = days[date] ?: DayMeals(),
            undated = lines.filter { date in it }.map { it.left }.sum(),
            notKnown = notKnownOn(date),
            notes = notes[date].orEmpty(),
        )
    }
    return MonthSummary(
        month = month,
        days = days,
        undated = lines.filter { it.isShown && it.days.start <= month.lastDay && it.days.endInclusive >= month.firstDay },
        asked = lines.firstOrNull { it.start?.start?.month == month && it.start.isOpen },
        total = totalOf(month),
    )
}

fun MealDiary.summaryOf(year: Int): YearSummary {
    val months = (1..12).map { totalOf(YearMonth(year, it)) }
    return YearSummary(year, months, months.sum())
}

private fun MealDiary.notKnownOn(date: LocalDate): Set<Meal> {
    // A line whose number the student or the card gave leaves nothing unknown on its days.
    if (lines.any { date in it.days && (it.isAnswered || it.start?.total != null) }) return emptySet()
    if (date < firstDay || date > lastDay) return Meal.entries.toSet()
    return possible.filter { date in it.days }.map { it.meal }.toSet()
}

private fun MealDiary.totalOf(month: YearMonth): MealBalance {
    val onDays = days.filterKeys { it.yearMonth == month }.values.map { it.total }
    val undated = lines.filter { it.days.endInclusive.yearMonth == month }.map { it.left }
    return (onDays + undated).sum()
}

private fun List<MealBalance>.sum(): MealBalance = fold(MealBalance.NONE, MealBalance::plus)

/** Rows of seven from Monday, null outside the month. */
fun calendarWeeks(month: YearMonth): List<List<LocalDate?>> {
    val before = List(month.firstDay.dayOfWeek.isoDayNumber - 1) { null }
    return (before + month.days).chunked(7) { week -> week + List(7 - week.size) { null } }
}
