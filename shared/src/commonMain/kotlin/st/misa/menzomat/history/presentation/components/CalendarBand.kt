package st.misa.menzomat.history.presentation.components

import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
import st.misa.menzomat.history.domain.meals.UndatedLine

/**
 * Whether the band over [date], a day one of the undated [lines] can be from, begins there and whether it ends there. A
 * line over a month's end goes on in the other month, so its band is not closed at the edge of this one.
 */
internal fun bandEnds(date: LocalDate, lines: List<UndatedLine>): Pair<Boolean, Boolean> {
    fun goesOnAfter(day: LocalDate) = lines.any { day >= it.days.start && day < it.until }
    return !goesOnAfter(date.minus(1, DateTimeUnit.DAY)) to !goesOnAfter(date)
}
