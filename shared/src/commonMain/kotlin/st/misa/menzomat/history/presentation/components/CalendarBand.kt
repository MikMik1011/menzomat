package st.misa.menzomat.history.presentation.components

import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
import st.misa.menzomat.history.domain.meals.MealRecord

/**
 * Whether the band over [date], a day of one of the undated [ranges], begins there and whether it ends there. A range
 * over a month's end goes on in the other month, so its band is not closed at the edge of this one.
 */
internal fun bandEnds(date: LocalDate, ranges: List<MealRecord>): Pair<Boolean, Boolean> {
    fun goesOnAfter(day: LocalDate) = ranges.any { day >= it.days.start && day < it.days.endInclusive }
    return !goesOnAfter(date.minus(1, DateTimeUnit.DAY)) to !goesOnAfter(date)
}
