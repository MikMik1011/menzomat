package st.misa.menzomat.history.presentation.components

import androidx.compose.runtime.Composable
import kotlinx.datetime.LocalDateRange
import kotlinx.datetime.yearMonth
import st.misa.menzomat.ui.platform.LocalPlatformServices

private const val NO_BREAK_SPACE = '\u00A0'

/**
 * The first and the last of [days], or the date when they are one day. Days of one month stay on one line; a longer text
 * can go on to a new one, since it may not fit at a large font.
 */
@Composable
internal fun daysText(days: LocalDateRange): String {
    val dates = LocalPlatformServices.current.dateFormatter
    val first = days.start
    val last = days.endInclusive
    if (first == last) return dates.mediumDate(first)
    val range = dates.dayRange(first, last)
    return if (first.yearMonth == last.yearMonth) range.map { if (it.isWhitespace()) NO_BREAK_SPACE else it }.joinToString("") else range
}
