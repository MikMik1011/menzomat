package st.misa.menzomat.history.domain.meals

import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateRange
import kotlinx.datetime.minus
import kotlinx.datetime.plus

/** Days in a row with a meal. [scanned] of them have one from a last transaction, and that is the streak's number. */
data class StreakDays(val days: LocalDateRange, val scanned: Int)

/** [current] is null when there is none now, and of streaks with the same number the latest is the [best]. */
data class MealStreak(val current: StreakDays?, val best: StreakDays)

/**
 * Null without a scanned day. A streak starts on one and goes on over every day with a meal, but only the scanned days
 * are in its number. An undated meal never fills a day, since days are never guessed. The current streak ends
 * yesterday or later: today is not over, and a phone's clock can be behind the card.
 */
internal fun MealDiary.streakOn(today: LocalDate): MealStreak? {
    val runs = mutableListOf<StreakDays>()
    for (date in days.filterValues { !it.total.isEmpty }.keys.sorted()) {
        val scanned = if (days.getValue(date).scanned.isEmpty) 0 else 1
        val run = runs.lastOrNull()
        if (run != null && run.days.endInclusive.plus(1, DateTimeUnit.DAY) == date) {
            runs[runs.lastIndex] = StreakDays(run.days.start..date, run.scanned + scanned)
        } else if (scanned > 0) {
            runs += StreakDays(date..date, scanned)
        }
    }
    val last = runs.lastOrNull() ?: return null
    val best = runs.reduce { best, run -> if (run.scanned >= best.scanned) run else best }
    return MealStreak(last.takeIf { it.days.endInclusive >= today.minus(1, DateTimeUnit.DAY) }, best)
}
