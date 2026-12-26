package st.misa.menzomat.history.domain.meals

import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateRange
import kotlinx.datetime.minus
import kotlinx.datetime.plus

/**
 * Days in a row with at least one meal known to be from that day. [current] is null when there is none now, and of
 * equally long ones the latest is the [best].
 */
data class MealStreak(val current: LocalDateRange?, val best: LocalDateRange)

/**
 * Null without any dated meal. An undated meal never fills a day, also when its range covers it, since days are never
 * guessed. The current streak ends yesterday or later: today is not over, and a phone's clock can be behind the card.
 */
internal fun MealHistory.streakOn(today: LocalDate): MealStreak? {
    val days = records.filter { it.isDated && !it.meals.isEmpty }.map { it.days.start }.distinct().sorted()
    if (days.isEmpty()) return null

    var run = days.first()..days.first()
    var best = run
    for (day in days.drop(1)) {
        run = if (run.endInclusive.plus(1, DateTimeUnit.DAY) == day) run.start..day else day..day
        if (run.size >= best.size) best = run
    }
    return MealStreak(run.takeIf { it.endInclusive >= today.minus(1, DateTimeUnit.DAY) }, best)
}
