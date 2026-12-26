package st.misa.menzomat.history.presentation.components

import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateRange

/** Whether the band over [days] begins on [date] and whether it ends there. At the edge of a week or a month it goes on. */
internal fun bandEnds(date: LocalDate, days: LocalDateRange): Pair<Boolean, Boolean> =
    (date == days.start) to (date == days.endInclusive)
