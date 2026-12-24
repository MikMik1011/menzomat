package st.misa.menzomat.history.domain.meals

import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
import kotlinx.datetime.plus

/** Days in a row with at least one meal known to be from that day. */
data class MealStreak(val current: Int, val best: Int)

/**
 * Null without any dated meal. An undated meal never fills a day, also when its range covers it, since days are never
 * guessed. The current streak ends yesterday or later: today is not over, and a phone's clock can be behind the card.
 */
internal fun MealHistory.streakOn(today: LocalDate): MealStreak? {
    val days = records.filter { it.isDated && !it.meals.isEmpty }.map { it.days.start }.distinct().sorted()
    if (days.isEmpty()) return null

    var run = 0
    var best = 0
    var before: LocalDate? = null
    for (day in days) {
        run = if (before?.plus(1, DateTimeUnit.DAY) == day) run + 1 else 1
        best = maxOf(best, run)
        before = day
    }
    val current = if (days.last() >= today.minus(1, DateTimeUnit.DAY)) run else 0
    return MealStreak(current, best)
}
